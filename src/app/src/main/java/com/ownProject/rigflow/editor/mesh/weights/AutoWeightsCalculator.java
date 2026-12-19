package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;

public final class AutoWeightsCalculator {
    MeshAttachmentModel meshAttachmentModel;
    FloatArray sourceVertices;
    int sourceHullLength;
    final FloatArray vertices = new FloatArray();
    final IntArray bonePointIndices = new IntArray();
    final FloatArray bonePoints = new FloatArray();
    final Array<BoneModel> bones = new Array<>();
    final IntArray boneSegments = new IntArray();
    int hullLength;
    int fixedLength;
    IntArray edges;
    ShortArray triangles;
    float mergeDistance;
    float clearanceDistance;
    boolean isMeshGeneration;
    public MeshOrientationSnapshot triangleMetrics;

    public ShortArray generateMeshVertices(MeshAttachmentModel mesh) {
        this.meshAttachmentModel = mesh;
        this.isMeshGeneration = true;
        this.sourceVertices = mesh.regionUvs;
        this.sourceHullLength = mesh.hullLength;
        int cornerCount = 0;
        int hullEnd = this.sourceHullLength;
        for (int j = 0; j < hullEnd; j += 2) {
            float u = this.sourceVertices.get(j);
            float v = this.sourceVertices.get(j + 1);
            if (!EditorGlobals.isEqual(u, 0.0f, 0.001f) && !EditorGlobals.isEqual(u, 1.0f, 0.001f) || !EditorGlobals.isEqual(v, 0.0f, 0.001f) && !EditorGlobals.isEqual(v, 1.0f, 0.001f)) continue;
            ++cornerCount;
        }
        boolean isRectangle = cornerCount == 4;
        if (isRectangle) {
            int hullLimit = this.sourceHullLength;
            for (int j = 0; j < hullLimit; j += 2) {
                float cornerU = this.sourceVertices.get(j);
                float cornerV = this.sourceVertices.get(j + 1);
                if (EditorGlobals.isEqual(cornerU, 0.0f, 0.001f) || EditorGlobals.isEqual(cornerV, 0.0f, 0.001f) || EditorGlobals.isEqual(cornerU, 1.0f, 0.001f) || EditorGlobals.isEqual(cornerV, 1.0f, 0.001f)) continue;
                isRectangle = false;
            }
        }
        if (isRectangle) {
            if (!this.generateGrid()) {
                return null;
            }
        } else {
            this.triangleMetrics = new MeshOrientationSnapshot(mesh);
            float area = this.computeMeshArea(mesh);
            int remainingVertices = Math.max(0, VertexAttachmentModel.maxVertexCount - (this.sourceVertices.size >> 1));
            float averageEdgeLength = this.computeAverageEdgeLength(this.sourceVertices, this.sourceHullLength, mesh.triangles);
            this.subdivideLongEdges(averageEdgeLength, Math.min(2, remainingVertices));
            this.initHullEdges();
            this.addInteriorVertices(true);
            this.triangulate();
            remainingVertices = Math.max(0, VertexAttachmentModel.maxVertexCount - (this.vertices.size >> 1));
            this.refineTriangles(area, averageEdgeLength, Math.min(4, remainingVertices));
            this.relaxVertices(1000, averageEdgeLength);
        }
        mesh.hullLength = this.hullLength;
        mesh.regionUvs.size = 0;
        mesh.regionUvs.addAll(this.vertices);
        mesh.edges.size = 0;
        mesh.edges.addAll(this.edges);
        return this.triangles;
    }

    public AutoWeightsResult computeAutoWeights(MeshAttachmentModel mesh, boolean showToast, boolean validate) {
        this.meshAttachmentModel = mesh;
        this.sourceVertices = mesh.worldVertices;
        this.sourceHullLength = mesh.hullLength;
        float area = this.computeMeshArea(mesh);
        float spacing = this.computeHullPerimeter() / Math.max(150.0f, (this.sourceHullLength / 2) * 1.5f);
        this.mergeDistance = spacing * 0.001f;
        this.clearanceDistance = spacing * 0.2f;
        this.subdivideHull(0, spacing);
        this.initHullEdges();
        this.addInteriorVertices(true);
        this.triangulate();
        int maxNewVertices = Math.min((this.sourceVertices.size >> 1) * 15, Math.max(0, VertexAttachmentModel.maxVertexCount - (this.sourceVertices.size >> 1)));
        if (maxNewVertices > 0) {
            this.refineTriangles(area, spacing, maxNewVertices);
        }
        if (!this.addBonePoints(spacing, showToast)) {
            return null;
        }
        if (maxNewVertices > 0) {
            this.relaxVertices(1000, spacing);
        }
        if (validate) {
            int vertexLength = this.vertices.size;
            int vertexIndex;
            for (vertexIndex = 0; vertexIndex < vertexLength; vertexIndex += 2) {
                if (!this.isNotNaN(this.vertices.get(vertexIndex), this.vertices.get(vertexIndex + 1))) {
                    throw new RuntimeException("Invalid vertex: " + vertexIndex);
                }
                if (this.triangles.contains((short)(vertexIndex / 2))) continue;
                throw new RuntimeException("Unreferenced vertex: " + vertexIndex);
            }
        }
        AutoWeightsResult result = new AutoWeightsResult();
        result.bonePoints = this.bonePoints.toArray();
        result.boneSegments = this.boneSegments.toArray();
        result.bonePointIndices = this.bonePointIndices.toArray();
        result.bones = this.bones;
        result.meshVertices = mesh.worldVertices.toArray();
        result.meshEdges = mesh.edges.toArray();
        result.meshTriangles = mesh.triangles.toArray();
        result.meshUvs = mesh.regionUvs.toArray();
        result.vertices = this.vertices.toArray();
        result.fixedLength = this.fixedLength;
        result.hullLength = this.hullLength;
        result.edges = this.edges.toArray();
        result.triangles = this.triangles.toArray();
        return result;
    }

    boolean generateGrid() {
        int maxVertices = this.sourceVertices.size / 2;
        float uRange = 1.0f;
        float vRange = 1.0f;
        float area = 1.0f;
        int density = 0;
        int rows;
        int columns;
        float stepV;
        float stepU;
        while (true) {
            float cellSize = (float)Math.sqrt(area / density);
            stepU = cellSize * Math.max(0.9f, this.meshAttachmentModel.y / this.meshAttachmentModel.x);
            stepV = cellSize * Math.max(0.9f, this.meshAttachmentModel.x / this.meshAttachmentModel.y);
            columns = Math.max(2, Math.round(uRange / stepU));
            rows = Math.max(2, Math.round(vRange / stepV));
            if (columns * rows > maxVertices) break;
            ++density;
        }
        stepU = uRange / (columns - 1);
        stepV = vRange / (rows - 1);
        if (columns * rows > VertexAttachmentModel.maxVertexCount) {
            return false;
        }
        this.meshAttachmentModel.resetToQuad();
        this.triangleMetrics = new MeshOrientationSnapshot(this.meshAttachmentModel);
        float u = 1.0f;
        int index;
        for (index = 1; index < columns; ++index) {
            this.addVertex(u, 1.0f);
            u -= stepU;
        }
        float v = 1.0f;
        for (index = 1; index < rows; ++index) {
            this.addVertex(0.0f, v);
            v -= stepV;
        }
        u = 0.0f;
        for (index = 1; index < columns; ++index) {
            this.addVertex(u, 0.0f);
            u += stepU;
        }
        v = 0.0f;
        for (index = 1; index < rows; ++index) {
            this.addVertex(1.0f, v);
            v += stepV;
        }
        this.initHullEdges();
        v = 1.0f - stepV;
        for (index = 2; index < rows; ++index) {
            u = 1.0f - stepU;
            for (int j = 2; j < columns; ++j) {
                this.addVertex(u, v);
                u -= stepU;
            }
            v -= stepV;
        }
        this.triangles = EditorGlobals.editor.triangulator.triangleIndices;
        this.triangles.size = 0;
        for (index = 1; index < columns; ++index) {
            int column = index - 1;
            for (int j = 1; j < rows; ++j) {
                int row = j - 1;
                int vertexA = row == 0 ? column : (column == 0 ? (columns - 1 << 1) + rows - 1 + rows - 1 - row : (columns - 1 << 1) + (rows - 1 << 1) + column - 1 + (row - 1) * (columns - 2));
                int vertexB = row == 0 ? index : (index == columns - 1 ? columns - 1 + row : (columns - 1 << 1) + (rows - 1 << 1) + index - 1 + (row - 1) * (columns - 2));
                int vertexC = j == rows - 1 ? columns - 1 + rows - 1 + columns - 1 - column : (column == 0 ? (columns - 1 << 1) + rows - 1 + rows - 1 - j : (columns - 1 << 1) + (rows - 1 << 1) + column - 1 + (j - 1) * (columns - 2));
                int vertexD = j == rows - 1 ? columns - 1 + rows - 1 + columns - 1 - index : (index == columns - 1 ? columns - 1 + j : (columns - 1 << 1) + (rows - 1 << 1) + index - 1 + (j - 1) * (columns - 2));
                this.triangles.add(vertexA);
                this.triangles.add(vertexB);
                this.triangles.add(vertexC);
                this.triangles.add(vertexB);
                this.triangles.add(vertexD);
                this.triangles.add(vertexC);
            }
        }
        this.meshAttachmentModel.meshWeights.sortTrianglesByBone(this.triangles);
        return true;
    }

    boolean addVertex(float x, float y) {
        if (!this.isNotNaN(x, y)) {
            return false;
        }
        if (this.hasNearbyVertex(this.vertices, x, y)) {
            return false;
        }
        this.vertices.add(x);
        this.vertices.add(y);
        return true;
    }

    boolean isNotNaN(float x, float y) {
        return !Float.isNaN(x) && !Float.isNaN(y);
    }

    float computeMeshArea(MeshAttachmentModel mesh) {
        float area = 0.0f;
        short[] triangleIndices = mesh.triangles.items;
        float[] points = this.sourceVertices.items;
        int indexCount = mesh.triangles.size;
        for (int j = 0; j < indexCount; j += 3) {
            int vertexA = triangleIndices[j] << 1;
            int vertexB = triangleIndices[j + 1] << 1;
            int vertexC = triangleIndices[j + 2] << 1;
            area += PolygonTriangulator.triangleArea(points[vertexA], points[vertexA + 1], points[vertexB], points[vertexB + 1], points[vertexC], points[vertexC + 1]);
        }
        return area;
    }

    float computeHullPerimeter() {
        float perimeter = 0.0f;
        float previousX = this.sourceVertices.get(this.sourceHullLength - 2);
        float previousY = this.sourceVertices.get(this.sourceHullLength - 1);
        for (int j = 0; j < this.sourceHullLength; j += 2) {
            float currentX = this.sourceVertices.get(j);
            float currentY = this.sourceVertices.get(j + 1);
            perimeter += Vector2.dst(previousX, previousY, currentX, currentY);
            previousX = currentX;
            previousY = currentY;
        }
        return perimeter;
    }

    void addInteriorVertices(boolean markFixed) {
        int length = this.sourceVertices.size;
        for (int j = this.sourceHullLength; j < length; j += 2) {
            Vector2 point = EditorGlobals.tempVec2(this.sourceVertices.get(j), this.sourceVertices.get(j + 1));
            int nearIndex = this.findNearestVertex(this.vertices, point.x, point.y, this.clearanceDistance, false);
            if (nearIndex > -1) {
                this.vertices.removeRange(nearIndex, nearIndex + 1);
            }
            if (this.hasNearbyVertex(this.vertices, point.x, point.y) || !this.isInsideHull(point.x, point.y) || !this.isNotNaN(point.x, point.y)) continue;
            this.vertices.insert(this.fixedLength, point.y);
            this.vertices.insert(this.fixedLength, point.x);
            if (!markFixed) continue;
            this.fixedLength += 2;
        }
    }

    boolean addBonePoints(float spacing, boolean showToast) {
        float mergeTolerance = spacing * 0.1f;
        int minSegments = 3;
        spacing *= 0.7f;
        Array<BoneModel> candidateBones = new Array<>(this.meshAttachmentModel.weights.bones);
        this.bonePoints.size = 0;
        this.boneSegments.size = 0;
        this.bonePointIndices.size = 0;
        this.bones.clear();
        ArraySelection<BoneModel> selection = EditorGlobals.ui.weightsPanel.bonesList.getSelection();
        OrderedSet<BoneModel> orderedSet = selection.items();
        int startIndex;
        BoneModel bone;
        int boneIndex;
        for (boneIndex = candidateBones.size - 1; boneIndex >= 0; --boneIndex) {
            bone = candidateBones.get(boneIndex);
            if (orderedSet.notEmpty() && !orderedSet.contains(bone)) {
                candidateBones.removeIndex(boneIndex);
                continue;
            }
            if (bone.length > 0.0f) continue;
            startIndex = this.addBonePoint(this.getBoneStart(bone, EditorGlobals.tempVec2A), mergeTolerance);
            this.bonePointIndices.add(startIndex / 2);
            Vector2 point = EditorGlobals.tempVec2(this.bonePoints.get(startIndex), this.bonePoints.get(startIndex + 1));
            if (!this.isInsideHull(point.x, point.y)) {
                // Not a handle after all: keep the handles in step with this.bones (the weights are read per bone).
                this.bonePointIndices.pop();
                candidateBones.removeIndex(boneIndex);
                continue;
            }
            this.bones.add(bone);
            int nearIndex = this.findNearestVertex(this.vertices, point.x, point.y, this.clearanceDistance, false);
            if (nearIndex > -1) {
                this.vertices.removeRange(nearIndex, nearIndex + 1);
            }
            int existingIndex = this.findNearestVertex(this.vertices, point.x, point.y, this.mergeDistance, true);
            if (existingIndex != -1 || !this.isNotNaN(point.x, point.y)) continue;
            this.vertices.insert(this.fixedLength, point.y);
            this.vertices.insert(this.fixedLength, point.x);
            this.fixedLength += 2;
        }
        for (boneIndex = candidateBones.size - 1; boneIndex >= 0; --boneIndex) {
            bone = candidateBones.get(boneIndex);
            if (bone.length == 0.0f) continue;
            if (orderedSet.notEmpty() && !orderedSet.contains(bone)) {
                candidateBones.removeIndex(boneIndex);
                continue;
            }
            startIndex = this.addBonePoint(this.getBoneStart(bone, EditorGlobals.tempVec2A), mergeTolerance);
            int endIndex = this.addBonePoint(this.getBoneEnd(bone, EditorGlobals.tempVec2A), mergeTolerance);
            Vector2 start = EditorGlobals.tempVec2(this.bonePoints.get(startIndex), this.bonePoints.get(startIndex + 1));
            Vector2 end = EditorGlobals.setTempVec2B(this.bonePoints.get(endIndex), this.bonePoints.get(endIndex + 1));
            float boneLength = end.dst(start);
            boolean isOutside = true;
            int segments = (int)EditorGlobals.ceilSnap(boneLength / spacing);
            if (segments < minSegments) {
                segments = minSegments;
            }
            for (int j = 0; j <= segments; ++j) {
                Vector2 samplePoint = EditorGlobals.setTempVec2C(start).lerp(end, (float)j / (float)segments);
                if (!this.isInsideHull(samplePoint.x, samplePoint.y)) continue;
                isOutside = false;
                int sampleNearIndex = this.findNearestVertex(this.vertices, samplePoint.x, samplePoint.y, this.clearanceDistance, false);
                if (sampleNearIndex > -1) {
                    int sampleRemoveIndex = sampleNearIndex;
                    this.vertices.removeRange(sampleRemoveIndex, sampleRemoveIndex + 1);
                }
                sampleNearIndex = this.findNearestVertex(this.vertices, samplePoint.x, samplePoint.y, this.mergeDistance * 10.0f, true);
                if (sampleNearIndex != -1 || !this.isNotNaN(samplePoint.x, samplePoint.y)) continue;
                this.vertices.insert(this.fixedLength, samplePoint.y);
                this.vertices.insert(this.fixedLength, samplePoint.x);
                this.fixedLength += 2;
            }
            if (isOutside) {
                candidateBones.removeIndex(boneIndex);
                continue;
            }
            this.bones.add(bone);
            this.boneSegments.add(startIndex / 2, endIndex / 2);
        }
        if (candidateBones.isEmpty()) {
            if (showToast) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("At least one bone must be inside the mesh."));
            }
            return false;
        }
        this.triangulate();
        return true;
    }

    int addBonePoint(Vector2 point, float tolerance) {
        int length = this.bonePoints.size;
        for (int j = 0; j < length; j += 2) {
            Vector2 existing = EditorGlobals.setTempVec2C(this.bonePoints.get(j), this.bonePoints.get(j + 1));
            if (!(point.dst(existing) < tolerance)) continue;
            return j;
        }
        this.bonePoints.add(point.x);
        this.bonePoints.add(point.y);
        return this.bonePoints.size - 2;
    }

    Vector2 getBoneStart(BoneModel bone, Vector2 out) {
        return out.set(bone.getWorldX(), bone.getWorldY());
    }

    Vector2 getBoneEnd(BoneModel bone, Vector2 out) {
        return Editor.localToWorld(bone, out.set(bone.length, 0.0f));
    }

    void refineTriangles(float meshArea, float spacing, int maxVertices) {
        int insertsSinceTriangulate = (this.fixedLength - this.hullLength) / 2;
        int remainingVertices = MathUtils.clamp((int)EditorGlobals.ceilSnap(meshArea / (spacing * spacing)) - insertsSinceTriangulate, 0, maxVertices);
        if (remainingVertices == 0) {
            remainingVertices = Math.min(maxVertices, 1);
        }
        int triangulateInterval = remainingVertices / 10;
        if (remainingVertices < 20) {
            triangulateInterval = 1;
        }
        insertsSinceTriangulate = 0;
        for (int firstPassInserts = (int)(remainingVertices * 0.66f); firstPassInserts > 0; --firstPassInserts) {
            float largestArea = 0.0f;
            int largestTriangle = 0;
            int triangleCount = this.triangles.size;
            for (int index = 0; index < triangleCount; index += 3) {
                int vertexA = this.triangles.get(index) << 1;
                int vertexB = this.triangles.get(index + 1) << 1;
                int vertexC = this.triangles.get(index + 2) << 1;
                if (vertexA >= this.fixedLength || vertexB >= this.fixedLength || vertexC >= this.fixedLength) continue;
                float area = PolygonTriangulator.triangleArea(this.vertices.get(vertexA), this.vertices.get(vertexA + 1), this.vertices.get(vertexB), this.vertices.get(vertexB + 1), this.vertices.get(vertexC), this.vertices.get(vertexC + 1));
                if (!(area > largestArea)) continue;
                largestArea = area;
                largestTriangle = index;
            }
            if (largestArea == 0.0f) break;
            int vertexA = this.triangles.get(largestTriangle) << 1;
            int vertexB = this.triangles.get(largestTriangle + 1) << 1;
            int vertexC = this.triangles.get(largestTriangle + 2) << 1;
            Vector2 center = PolygonTriangulator.triangleCentroid(this.vertices.get(vertexA), this.vertices.get(vertexA + 1), this.vertices.get(vertexB), this.vertices.get(vertexB + 1), this.vertices.get(vertexC), this.vertices.get(vertexC + 1), EditorGlobals.tempVec2A);
            short newVertex = (short)(this.vertices.size >> 1);
            if (!this.addVertex(center.x, center.y)) break;
            short a = (short)(vertexA >> 1);
            short b = (short)(vertexB >> 1);
            short c = (short)(vertexC >> 1);
            this.triangles.set(largestTriangle, a);
            this.triangles.set(largestTriangle + 1, b);
            this.triangles.set(largestTriangle + 2, newVertex);
            this.triangles.add(a);
            this.triangles.add(c);
            this.triangles.add(newVertex);
            this.triangles.add(b);
            this.triangles.add(c);
            this.triangles.add(newVertex);
            --remainingVertices;
            if (++insertsSinceTriangulate != triangulateInterval) continue;
            this.triangulate();
            insertsSinceTriangulate = 0;
        }
        insertsSinceTriangulate = 0;
        while (remainingVertices > 0) {
            float largestArea = 0.0f;
            int largestTriangle = 0;
            int triangleCount = this.triangles.size;
            for (int index = 0; index < triangleCount; index += 3) {
                int vertexA = this.triangles.get(index) << 1;
                int vertexB = this.triangles.get(index + 1) << 1;
                int vertexC = this.triangles.get(index + 2) << 1;
                float area = PolygonTriangulator.triangleArea(this.vertices.get(vertexA), this.vertices.get(vertexA + 1), this.vertices.get(vertexB), this.vertices.get(vertexB + 1), this.vertices.get(vertexC), this.vertices.get(vertexC + 1));
                if (!(area > largestArea)) continue;
                largestArea = area;
                largestTriangle = index;
            }
            if (largestArea == 0.0f) break;
            int vertexA = this.triangles.get(largestTriangle) << 1;
            int vertexB = this.triangles.get(largestTriangle + 1) << 1;
            int vertexC = this.triangles.get(largestTriangle + 2) << 1;
            Vector2 center = PolygonTriangulator.triangleCentroid(this.vertices.get(vertexA), this.vertices.get(vertexA + 1), this.vertices.get(vertexB), this.vertices.get(vertexB + 1), this.vertices.get(vertexC), this.vertices.get(vertexC + 1), EditorGlobals.tempVec2A);
            short newVertex = (short)(this.vertices.size >> 1);
            if (!this.addVertex(center.x, center.y)) break;
            short a = (short)(vertexA >> 1);
            short b = (short)(vertexB >> 1);
            short c = (short)(vertexC >> 1);
            this.triangles.set(largestTriangle, a);
            this.triangles.set(largestTriangle + 1, b);
            this.triangles.set(largestTriangle + 2, newVertex);
            this.triangles.add(a);
            this.triangles.add(c);
            this.triangles.add(newVertex);
            this.triangles.add(b);
            this.triangles.add(c);
            this.triangles.add(newVertex);
            --remainingVertices; // counted for every vertex added, not only between triangulations
            if (++insertsSinceTriangulate != triangulateInterval && remainingVertices != 0) continue;
            this.triangulate();
            insertsSinceTriangulate = 0;
        }
    }

    void triangulate() {
        try {
            this.triangles = EditorGlobals.editor.triangulator.triangulate(this.vertices, this.vertices.size, this.hullLength, this.edges, this.isMeshGeneration, this.meshAttachmentModel.x, this.meshAttachmentModel.y);
        }
        catch (Throwable e) {
            throw new RuntimeException("Triangulation failed.", e);
        }
    }

    void subdivideHull(int minSegments, float spacing) {
        int addedCount = 0;
        Vector2 previous = new Vector2(this.sourceVertices.get(this.sourceHullLength - 2), this.sourceVertices.get(this.sourceHullLength - 1));
        Vector2 current = new Vector2();
        Vector2 point = new Vector2();
        for (int j = 0; j < this.sourceHullLength; j += 2) {
            current.set(this.sourceVertices.get(j), this.sourceVertices.get(j + 1));
            float distance = previous.dst(current);
            int segments = (int)EditorGlobals.ceilSnap(distance / spacing);
            if (segments < minSegments) {
                segments = minSegments;
            }
            for (int k = 1; k < segments; ++k) {
                point.set(previous).lerp(current, (float)k / (float)segments);
                this.addVertex(point.x, point.y);
                ++addedCount;
            }
            this.addVertex(current.x, current.y);
            previous.set(current);
        }
    }

    void subdivideLongEdges(float maxLength, int maxInserts) {
        Array<AutoWeightCandidate> candidates = new Array<>();
        AutoWeightCandidate first = null;
        AutoWeightCandidate last = null;
        for (int index = 0; index < this.sourceHullLength; index += 2) {
            AutoWeightCandidate candidate = new AutoWeightCandidate(this);
            candidate.x = this.sourceVertices.get(index);
            candidate.y = this.sourceVertices.get(index + 1);
            float nextX;
            float nextY;
            if (index == this.sourceHullLength - 2) {
                nextX = this.sourceVertices.get(0);
                nextY = this.sourceVertices.get(1);
            } else {
                nextX = this.sourceVertices.get(index + 2);
                nextY = this.sourceVertices.get(index + 3);
            }
            candidate.edgeLength = Vector2.dst(candidate.x, candidate.y, nextX, nextY);
            if (first == null) {
                first = candidate;
            } else {
                last.next = candidate;
            }
            last = candidate;
            candidates.add(candidate);
        }
        while (maxInserts > 0) {
            candidates.sort();
            boolean inserted = false;
            int candidateCount = candidates.size;
            for (int j = 0; j < candidateCount && maxInserts > 0; ++j) {
                AutoWeightCandidate current = candidates.get(j);
                if (!(current.edgeLength >= maxLength)) continue;
                inserted = true;
                current.edgeLength /= 2.0f;
                AutoWeightCandidate next = current.next;
                if (next == null) {
                    next = first;
                }
                AutoWeightCandidate midpoint = new AutoWeightCandidate(this);
                midpoint.x = (current.x + next.x) / 2.0f;
                midpoint.y = (current.y + next.y) / 2.0f;
                midpoint.edgeLength = current.edgeLength;
                candidates.add(midpoint);
                midpoint.next = current.next;
                current.next = midpoint;
                --maxInserts;
            }
            if (!inserted) {
                break;
            }
        }
        AutoWeightCandidate node = first;
        while (node != null) {
            this.addVertex(node.x, node.y);
            node = node.next;
        }
    }

    void initHullEdges() {
        this.fixedLength = this.hullLength = this.vertices.size;
        this.edges = new IntArray();
        for (int j = 2; j < this.hullLength; j += 2) {
            this.edges.add(j - 2, j);
        }
        this.edges.add(this.hullLength - 2, 0);
    }

    void relaxVertices(int maxIterations, float spacing) {
        IntArray neighbors = new IntArray();
        FloatArray relaxed = new FloatArray(true, this.vertices.items, 0, this.fixedLength);
        long startMillis = System.currentTimeMillis();
        for (int j = 0; j < maxIterations; ++j) {
            float maxMove = 0.0f;
            int vertexLength = this.vertices.size;
            for (int k = this.fixedLength; k < vertexLength; k += 2) {
                neighbors.size = 0;
                int indexCount = this.triangles.size;
                int vertexC;
                int vertexB;
                int vertexA;
                for (int triangleIndex = 0; triangleIndex < indexCount; triangleIndex += 3) {
                    vertexA = this.triangles.get(triangleIndex) << 1;
                    vertexB = this.triangles.get(triangleIndex + 1) << 1;
                    vertexC = this.triangles.get(triangleIndex + 2) << 1;
                    if (vertexA == k) {
                        if (!neighbors.contains(vertexB)) {
                            neighbors.add(vertexB);
                        }
                        if (neighbors.contains(vertexC)) continue;
                        neighbors.add(vertexC);
                        continue;
                    }
                    if (vertexB == k) {
                        if (!neighbors.contains(vertexA)) {
                            neighbors.add(vertexA);
                        }
                        if (neighbors.contains(vertexC)) continue;
                        neighbors.add(vertexC);
                        continue;
                    }
                    if (vertexC != k) continue;
                    if (!neighbors.contains(vertexA)) {
                        neighbors.add(vertexA);
                    }
                    if (neighbors.contains(vertexB)) continue;
                    neighbors.add(vertexB);
                }
                if (neighbors.size < 3) {
                    relaxed.add(this.vertices.get(k));
                    relaxed.add(this.vertices.get(k + 1));
                    continue;
                }
                float sumX = 0.0f;
                float sumY = 0.0f;
                vertexB = neighbors.size;
                for (vertexA = 0; vertexA < vertexB; ++vertexA) {
                    vertexC = neighbors.get(vertexA);
                    sumX += this.vertices.get(vertexC);
                    sumY += this.vertices.get(vertexC + 1);
                }
                Vector2 target = EditorGlobals.tempVec2B.set(sumX / neighbors.size, sumY / neighbors.size);
                Vector2 current = EditorGlobals.tempVec2A.set(this.vertices.get(k), this.vertices.get(k + 1));
                target.lerp(current, 0.2f);
                if (!this.hasNearbyVertex(relaxed, target.x, target.y) && this.isNotNaN(target.x, target.y)) {
                    relaxed.add(target.x);
                    relaxed.add(target.y);
                } else {
                    relaxed.add(current.x);
                    relaxed.add(current.y);
                }
                maxMove = Math.max(maxMove, current.dst(target));
            }
            this.vertices.size = 0;
            this.vertices.addAll(relaxed);
            this.triangulate();
            if (maxMove < spacing * 0.01f || System.currentTimeMillis() - startMillis > 1000L) break;
            relaxed.truncate(this.fixedLength);
        }
    }

    boolean isInsideHull(float x, float y) {
        return PolygonGeometry.isPointInPolygon(this.sourceVertices.items, this.sourceHullLength, x, y, false);
    }

    boolean hasNearbyVertex(FloatArray points, float x, float y) {
        return this.findNearestVertex(points, x, y, this.mergeDistance, true) != -1;
    }

    int findNearestVertex(FloatArray points, float x, float y, float maxDistance, boolean includeFixed) {
        float nearestDistance = Integer.MAX_VALUE;
        int nearestIndex = -1;
        Vector2 point = EditorGlobals.setTempVec2D(x, y);
        int length = points.size;
        for (int j = 0; j < length; j += 2) {
            float distance = point.dst(points.get(j), points.get(j + 1));
            if (!(distance < maxDistance) || !(distance < nearestDistance) || !includeFixed && j < this.fixedLength) continue;
            nearestDistance = distance;
            nearestIndex = j;
        }
        return nearestIndex;
    }

    float computeAverageEdgeLength(FloatArray points, int hullEnd, ShortArray triangleIndices) {
        int vertexCount = points.size >> 1;
        int edgeCount = 0;
        float totalLength = 0.0f;
        IntSet visitedEdges = new IntSet(triangleIndices.size);
        int indexCount = triangleIndices.size;
        for (int j = 0; j < indexCount; j += 3) {
            int vertexA = triangleIndices.get(j) << 1;
            int vertexB = triangleIndices.get(j + 1) << 1;
            int vertexC = triangleIndices.get(j + 2) << 1;
            if (!VertexAttachmentModel.isHullEdge(vertexA, vertexB, hullEnd) && this.markEdge(visitedEdges, vertexA, vertexB, vertexCount)) {
                totalLength += Vector2.dst(points.get(vertexA), points.get(vertexA + 1), points.get(vertexB), points.get(vertexB + 1));
                ++edgeCount;
            }
            if (!VertexAttachmentModel.isHullEdge(vertexB, vertexC, hullEnd) && this.markEdge(visitedEdges, vertexB, vertexC, vertexCount)) {
                totalLength += Vector2.dst(points.get(vertexC), points.get(vertexC + 1), points.get(vertexB), points.get(vertexB + 1));
                ++edgeCount;
            }
            if (VertexAttachmentModel.isHullEdge(vertexC, vertexA, hullEnd) || !this.markEdge(visitedEdges, vertexC, vertexA, vertexCount)) continue;
            totalLength += Vector2.dst(points.get(vertexA), points.get(vertexA + 1), points.get(vertexC), points.get(vertexC + 1));
            ++edgeCount;
        }
        return totalLength / edgeCount;
    }

    boolean markEdge(IntSet edgeSet, int from, int to, int vertexCount) {
        if (from > to) {
            int swap = from;
            from = to;
            to = swap;
        }
        return edgeSet.add((from >> 1) + (to >> 1) * vertexCount);
    }
}

