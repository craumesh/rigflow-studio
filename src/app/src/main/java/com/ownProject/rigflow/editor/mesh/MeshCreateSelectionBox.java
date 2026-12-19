package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentSnapshot;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.ViewportToolRenderer;

public class MeshCreateSelectionBox extends MeshVertexSelectionBox {
    private static final FloatArray hullPolygon = new FloatArray();
    public final Vector2 newVertexPosition = new Vector2();
    public boolean isInsideHull;
    private DeferredAction syncAction;
    private boolean isCreatingEdge;
    public int edgeIndex = -1;
    public boolean hasCreatedEndVertex;
    private int startVertex;
    public int endVertex;
    private VertexAttachmentSnapshot snapshot;

    public MeshCreateSelectionBox(MeshAttachmentModel mesh) {
        super(MeshAttachmentModel.class);
        this.syncAction = new DeferredAction(true) {
            @Override
            public void execute() {
                mesh.updateAttachment();
                mesh.triangulate();
            }
        };
    }

    @Override
    public final boolean updateMesh() {
        boolean triangulated = ((MeshAttachmentModel)this.activeTarget).triangulate();
        super.updateMesh();
        return triangulated;
    }

    @Override
    public void onMouseMoved(Vector2 position, boolean isOffscreen) {
        this.isInsideHull = false;
        if (!EditorGlobals.isCtrlDown()) {
            ViewportToolRenderer viewportToolRenderer = EditorGlobals.editor.selectionMgr.getVertexRenderer();
            viewportToolRenderer.setAttachment((VertexAttachmentModel)this.activeTarget);
            hullPolygon.size = 0;
            float hullSize = ((MeshAttachmentModel)this.activeTarget).hullLength;
            for (int j = 0; j < hullSize; j += 2) {
                Vector2 hullPoint = viewportToolRenderer.getVertexPositionA(j);
                hullPolygon.add(hullPoint.x);
                hullPolygon.add(hullPoint.y);
            }
            this.isInsideHull = PolygonGeometry.isPointInPolygon(MeshCreateSelectionBox.hullPolygon.items, MeshCreateSelectionBox.hullPolygon.size, position.x, position.y, false);
        }
        if (this.isInsideHull) {
            this.newVertexPosition.set(position);
            this.cursor = this.cursorPlusDrawable;
        } else {
            this.cursor = this.cursorPlusTintedDrawable;
        }
    }

    @Override
    public boolean tap(float x, float y, int clickCount, int button) {
        if (super.tap(x, y, clickCount, button)) {
            return true;
        }
        if (this.isInsideHull && !this.hasHoveredVertex() && !this.hasHoveredEdge()) {
            if (((MeshAttachmentModel)this.activeTarget).vertices.size >> 1 >= VertexAttachmentModel.maxVertexCount) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("The maximum number of vertices has been reached."));
                return false;
            }
            UndoManager.beginGroup();
            this.insertVertex(this.newVertexPosition);
            this.updateMesh();
            EditorGlobals.editor.selectionMgr.clear();
            UndoManager.commitGroup();
            return true;
        }
        return false;
    }

    @Override
    public final boolean onDragStart() {
        this.isCreatingEdge = false;
        this.endVertex = -1;
        this.hasCreatedEndVertex = false;
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
        if (mesh.vertices.size >> 1 >= VertexAttachmentModel.maxVertexCount) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("The maximum number of vertices has been reached."));
            return false;
        }
        if (this.hasHoveredVertex()) {
            UndoManager.beginGroup();
            UndoManager.record(mesh);
            UndoManager.record(mesh.vertices);
            UndoManager.record(mesh.edges);
            UndoManager.record(mesh.regionUvs);
            UndoManager.record(mesh.weights.weights);
            for (MeshAttachmentModel linkedMesh : mesh.linkedMeshes) {
                UndoManager.record(linkedMesh);
            }
            this.startVertex = this.hoveredVertexIndex;
            this.isCreatingEdge = true;
        } else if (this.hasHoveredEdge()) {
            UndoManager.beginGroup();
            UndoManager.setUnlimitedHistory(false);
            int undoMark = UndoManager.getLatestRecordId();
            UndoManager.record(mesh);
            UndoManager.record(mesh.vertices);
            UndoManager.record(mesh.edges);
            UndoManager.record(mesh.regionUvs);
            UndoManager.record(mesh.weights.weights);
            for (MeshAttachmentModel linkedMesh : mesh.linkedMeshes) {
                UndoManager.record(linkedMesh);
            }
            this.startVertex = this.insertVertexOnEdge(this.hoveredEdgeIndex, this.hoveredEdgeX, this.hoveredEdgeY);
            if (!this.updateMesh()) {
                UndoManager.rollbackTo(undoMark);
                UndoManager.setUnlimitedHistory(true);
                return true;
            }
            UndoManager.setUnlimitedHistory(true);
            this.isCreatingEdge = true;
        } else if (this.isInsideHull) {
            UndoManager.beginGroup();
            UndoManager.setUnlimitedHistory(false);
            int undoMark = UndoManager.getLatestRecordId();
            UndoManager.record(mesh);
            UndoManager.record(mesh.vertices);
            UndoManager.record(mesh.edges);
            UndoManager.record(mesh.regionUvs);
            UndoManager.record(mesh.weights.weights);
            for (MeshAttachmentModel linkedMesh : mesh.linkedMeshes) {
                UndoManager.record(linkedMesh);
            }
            this.startVertex = this.insertVertex(this.newVertexPosition);
            if (this.startVertex == -1 || !this.updateMesh()) {
                UndoManager.rollbackTo(undoMark);
                UndoManager.setUnlimitedHistory(true);
                return true;
            }
            UndoManager.setUnlimitedHistory(true);
            this.isCreatingEdge = true;
        }
        if (this.isCreatingEdge) {
            this.snapshot = ((MeshAttachmentModel)this.activeTarget).createVertexSnapshot();
            EditorGlobals.editor.selectionMgr.clear();
        }
        return true;
    }

    @Override
    public final void onDrag(Vector2 position) {
        if (!this.isCreatingEdge) {
            return;
        }
        this.cancelEndVertex();
        EditorGlobals.editor.selectionMgr.updateHover();
        if (this.isCreatingEdge && EditorGlobals.isShiftDown()) {
            ViewportToolRenderer viewportToolRenderer = EditorGlobals.editor.selectionMgr.getVertexRenderer();
            viewportToolRenderer.setAttachment((VertexAttachmentModel)this.activeTarget);
            Vector2 startPosition = viewportToolRenderer.getVertexPosition(this.startVertex, EditorGlobals.tempVec2A);
            ((MeshAttachmentModel)this.activeTarget).worldVertices.get(this.startVertex);
            ((MeshAttachmentModel)this.activeTarget).worldVertices.get(this.startVertex + 1);
            if (Math.abs(startPosition.x - position.x) > Math.abs(startPosition.y - position.y)) {
                this.newVertexPosition.y = startPosition.y;
            } else {
                this.newVertexPosition.x = startPosition.x;
            }
        }
        if (this.hasHoveredVertex()) {
            if (this.hoveredVertexIndex == this.startVertex) {
                return;
            }
            this.endVertex = this.hoveredVertexIndex;
        } else if (this.hasHoveredEdge()) {
            this.endVertex = this.insertVertexOnEdge(this.hoveredEdgeIndex, this.hoveredEdgeX, this.hoveredEdgeY);
            if (this.endVertex <= this.startVertex) {
                this.startVertex += 2;
            }
            this.hasCreatedEndVertex = true;
        } else if (this.isInsideHull) {
            this.endVertex = this.insertVertex(this.newVertexPosition);
            if (this.endVertex == -1) {
                return;
            }
            this.hasCreatedEndVertex = true;
        } else {
            return;
        }
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
        if (!mesh.hasEdge(this.startVertex, this.endVertex)) {
            this.edgeIndex = mesh.addEdge(this.startVertex, this.endVertex);
            if (mesh.isHullVertex(this.startVertex) && mesh.isHullVertex(this.endVertex)) {
                float startU = mesh.regionUvs.get(this.startVertex);
                float startV = mesh.regionUvs.get(this.startVertex + 1);
                float endU = mesh.regionUvs.get(this.endVertex);
                float endV = mesh.regionUvs.get(this.endVertex + 1);
                if (!PolygonGeometry.isPointInPolygon(mesh.regionUvs.items, mesh.hullLength, (startU + endU) / 2.0f, (startV + endV) / 2.0f, false)) {
                    IntArray hullPath = new IntArray();
                    int hullVertex = this.startVertex;
                    while (true) {
                        if (hullVertex >= mesh.hullLength) {
                            hullVertex = 0;
                        }
                        hullPath.add(hullVertex);
                        if (hullVertex == this.endVertex) break;
                        hullVertex += 2;
                    }
                    if (mesh.polygonContainsHullVertex(hullPath)) {
                        hullPath.size = 0;
                        hullVertex = this.startVertex;
                        while (true) {
                            if (hullVertex < 0) {
                                hullVertex = mesh.hullLength - 2;
                            }
                            hullPath.add(hullVertex);
                            if (hullVertex == this.endVertex) break;
                            hullVertex -= 2;
                        }
                    }
                    hullPath.removeIndex(0);
                    hullPath.pop();
                    boolean sameSide = true;
                    int side = 0;
                    int pathSize = hullPath.size;
                    for (int pathIndex = 0; pathIndex < pathSize; ++pathIndex) {
                        int pathVertex = hullPath.get(pathIndex);
                        float vertexU = mesh.regionUvs.get(pathVertex);
                        float vertexV = mesh.regionUvs.get(pathVertex + 1);
                        int pointSide = Intersector.pointLineSide(startU, startV, endU, endV, vertexU, vertexV);
                        if (side == 0) {
                            side = pointSide;
                        }
                        if (side != pointSide || pointSide == 0) {
                            sameSide = false;
                            break;
                        }
                    }
                    if (sameSide) {
                        hullPath.sort();
                        for (int pathIndex = hullPath.size - 1; pathIndex >= 0; --pathIndex) {
                            mesh.removeFromHull(hullPath.get(pathIndex));
                        }
                        this.endVertex = mesh.edges.get(this.edgeIndex + 1);
                    }
                }
            }
        } else {
            this.edgeIndex = -1;
        }
        if (!this.updateMesh()) {
            this.cancelEndVertex();
        }
    }

    @Override
    public final void onDragEnd() {
        this.isCreatingEdge = false;
        this.hasCreatedEndVertex = false;
        this.edgeIndex = -1;
        UndoManager.commitGroup();
    }

    private void cancelEndVertex() {
        if (this.endVertex == -1) {
            return;
        }
        if (this.hasCreatedEndVertex && this.endVertex < this.startVertex) {
            this.startVertex -= 2;
        }
        this.hasCreatedEndVertex = false;
        this.endVertex = -1;
        this.snapshot.restore((VertexAttachmentModel)this.activeTarget);
        this.updateMesh();
    }

    @Override
    public final void deleteVertices(IntArray vertices) {
        int count = vertices.size;
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        if (meshAttachmentModel.vertices.size - (count << 1) < 6) {
            return;
        }
        UndoManager.record(this.syncAction);
        UndoManager.record(this.activeTarget);
        UndoManager.record(meshAttachmentModel.vertices);
        UndoManager.record(meshAttachmentModel.edges);
        UndoManager.record(meshAttachmentModel.regionUvs);
        UndoManager.record(meshAttachmentModel.weights.weights);
        for (MeshAttachmentModel mesh : meshAttachmentModel.linkedMeshes) {
            UndoManager.record(mesh);
        }
        MeshVertexSnapshot backup = meshAttachmentModel.createVertexSnapshot();
        for (int j = 0; j < count; ++j) {
            meshAttachmentModel.removeVertexEdges(vertices.get(j), true);
        }
        IntArray outsideVertices = meshAttachmentModel.getVerticesOutsideHull();
        for (int index = 0; index < count; ++index) {
            int removedVertex = vertices.get(index);
            boolean wasTriangle = meshAttachmentModel.hullLength == 6;
            int[] hullNeighbors = null;
            if (meshAttachmentModel.isHullVertex(removedVertex)) {
                hullNeighbors = meshAttachmentModel.getAdjacentHullVertices(removedVertex);
                meshAttachmentModel.addEdge(hullNeighbors[0], hullNeighbors[1]);
                meshAttachmentModel.hullLength -= 2;
            }
            meshAttachmentModel.removeVertex(removedVertex);
            for (int k = 0; k < count; ++k) {
                if (vertices.get(k) < removedVertex) continue;
                vertices.incr(k, -2);
            }
            int outsideCount = outsideVertices.size;
            for (int k = 0; k < outsideCount; ++k) {
                if (outsideVertices.get(k) < removedVertex) continue;
                outsideVertices.incr(k, -2);
            }
            if (hullNeighbors == null) continue;
            if (hullNeighbors[0] >= removedVertex) {
                hullNeighbors[0] = hullNeighbors[0] - 2;
            }
            if (hullNeighbors[1] >= removedVertex) {
                hullNeighbors[1] = hullNeighbors[1] - 2;
            }
            boolean firstPass = true;
            int[] farthest;
            while ((farthest = meshAttachmentModel.findFarthestOutsideVertex(outsideVertices)) != null) {
                removedVertex = farthest[0];
                int hullStart = farthest[1];
                int hullEnd = farthest[2];
                if (firstPass) {
                    hullStart = hullNeighbors[0];
                    hullEnd = hullNeighbors[1];
                }
                meshAttachmentModel.removeEdgeBetween(hullStart, hullEnd);
                meshAttachmentModel.addEdge(hullStart, removedVertex);
                meshAttachmentModel.addEdge(removedVertex, hullEnd);
                if (firstPass) {
                    firstPass = false;
                    if (wasTriangle) {
                        meshAttachmentModel.addEdge(hullNeighbors[0], hullNeighbors[1]);
                    }
                }
                IntArray movedVertices = new IntArray();
                movedVertices.add(removedVertex);
                meshAttachmentModel.insertIntoHull(movedVertices, hullEnd);
                for (int k = 0; k < count; ++k) {
                    int vertex = vertices.get(k);
                    if (vertex == removedVertex) {
                        vertices.set(k, hullEnd);
                        continue;
                    }
                    if (vertex < hullEnd || vertex >= removedVertex) continue;
                    vertices.set(k, vertex + 2);
                }
                int outsideSize = outsideVertices.size;
                for (int k = 0; k < outsideSize; ++k) {
                    if (outsideVertices.get(k) >= removedVertex) continue;
                    outsideVertices.incr(k, 2);
                }
            }
        }
        meshAttachmentModel.clearTriangleEdges();
        if (!meshAttachmentModel.isValidMesh()) {
            backup.restore((VertexAttachmentModel)this.activeTarget);
            if (vertices.size == 1) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Vertex could not be deleted."));
            } else {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Vertices could not be deleted."));
            }
        }
    }

    @Override
    protected final WeightedVertexData insertVertex(int edge, int edgeStart, int edgeEnd, boolean isHullEdge, int insertIndex, float alpha, Vector2 position) {
        UndoManager.record(this.syncAction);
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
        UndoManager.record(mesh.regionUvs);
        UndoManager.record(mesh.weights.weights);
        for (MeshAttachmentModel linkedMesh : mesh.linkedMeshes) {
            UndoManager.record(linkedMesh);
        }
        Vector2 uv = new Vector2(mesh.regionUvs.get(edgeStart), mesh.regionUvs.get(edgeStart + 1));
        Vector2 endUv = new Vector2(mesh.regionUvs.get(edgeEnd), mesh.regionUvs.get(edgeEnd + 1));
        uv = new Vector2(endUv).sub(uv).scl(alpha).add(uv);
        mesh.regionUvs.insert(insertIndex, MathUtils.clamp(uv.y, 0.0f, 1.0f));
        mesh.regionUvs.insert(insertIndex, MathUtils.clamp(uv.x, 0.0f, 1.0f));
        WeightedVertexData startWeights = mesh.weights.weights.get(edgeStart / 2);
        WeightedVertexData endWeights = mesh.weights.weights.get(edgeEnd / 2);
        WeightedVertexData newWeights = super.insertVertex(edge, edgeStart, edgeEnd, isHullEdge, insertIndex, alpha, position);
        for (int j = mesh.weights.bones.size - 1; j >= 0; --j) {
            int boneIndex = newWeights.floatItems.size - 1 - j;
            float startWeight = startWeights.floatItems.get(boneIndex);
            float endWeight = endWeights.floatItems.get(boneIndex);
            float weight = Interpolation.linear.apply(startWeight, endWeight, alpha);
            newWeights.floatItems.set(newWeights.floatItems.size - 1 - j, MathUtils.clamp(weight, 0.0f, 1.0f));
        }
        return newWeights;
    }

    private int insertVertex(Vector2 position) {
        return MeshCreateSelectionBox.insertVertexInTriangle((MeshAttachmentModel)this.activeTarget, position, this.syncAction);
    }

    @Override
    public final boolean keyDown(int keycode) {
        this.onDrag(EditorGlobals.editor.screenToWorld(Gdx.input.getX(), Gdx.input.getY()));
        return super.keyDown(keycode);
    }

    @Override
    public final boolean keyUp(int keycode) {
        this.onDrag(EditorGlobals.editor.screenToWorld(Gdx.input.getX(), Gdx.input.getY()));
        return super.keyUp(keycode);
    }

    private static int insertVertexInTriangle(MeshAttachmentModel mesh, Vector2 position, DeferredAction undoAction) {
        float[] regionUvs = mesh.regionUvs.items;
        float[] vertices = mesh.vertices.items;
        ShortArray triangles = mesh.triangles;
        ViewportToolRenderer viewportToolRenderer = EditorGlobals.editor.selectionMgr.getVertexRenderer();
        viewportToolRenderer.setAttachment(mesh);
        Vector2 barycentric = new Vector2();
        for (int j = 0; j < triangles.size; j += 3) {
            int first = triangles.get(j) << 1;
            int second = triangles.get(j + 1) << 1;
            int third = triangles.get(j + 2) << 1;
            Vector2 screenA = viewportToolRenderer.getVertexPositionA(first);
            Vector2 screenB = viewportToolRenderer.getVertexPositionB(second);
            Vector2 screenC = viewportToolRenderer.getVertexPositionC(third);
            PolygonTriangulator.toBarycoord(position, screenA, screenB, screenC, barycentric);
            if (!PolygonTriangulator.barycoordInsideTriangle(barycentric)) continue;
            if (undoAction != null) {
                UndoManager.record(undoAction);
                UndoManager.record(mesh.regionUvs);
                UndoManager.record(mesh.weights.weights);
                UndoManager.record(mesh.vertices);
            }
            Vector2 uvA = new Vector2(regionUvs[first], regionUvs[first + 1]);
            Vector2 uvB = new Vector2(regionUvs[second], regionUvs[second + 1]);
            Vector2 uvC = new Vector2(regionUvs[third], regionUvs[third + 1]);
            Vector2 uvPoint = PolygonTriangulator.fromBarycoord(barycentric, uvA, uvB, uvC, new Vector2());
            mesh.regionUvs.add(MathUtils.clamp(uvPoint.x, 0.0f, 1.0f));
            mesh.regionUvs.add(MathUtils.clamp(uvPoint.y, 0.0f, 1.0f));
            Vector2 posA = new Vector2(vertices[first], vertices[first + 1]);
            Vector2 posB = new Vector2(vertices[second], vertices[second + 1]);
            Vector2 posC = new Vector2(vertices[third], vertices[third + 1]);
            Vector2 newPos = PolygonTriangulator.fromBarycoord(barycentric, posA, posB, posC, new Vector2());
            mesh.addVertex(newPos.x, newPos.y);
            WeightedVertexData weightsA = mesh.weights.weights.get(first / 2);
            WeightedVertexData weightsB = mesh.weights.weights.get(second / 2);
            WeightedVertexData weightsC = mesh.weights.weights.get(third / 2);
            WeightedVertexData newWeights = mesh.weights.insertVertex(mesh.vertices.size - 2, newPos.x, newPos.y);
            for (int k = mesh.weights.bones.size - 1; k >= 0; --k) {
                int weightIndex = newWeights.floatItems.size - 1 - k;
                float weightA = weightsA.floatItems.get(weightIndex);
                float weightB = weightsB.floatItems.get(weightIndex);
                float weightC = weightsC.floatItems.get(weightIndex);
                float weight = PolygonTriangulator.fromBarycoord(barycentric, weightA, weightB, weightC);
                newWeights.floatItems.set(newWeights.floatItems.size - 1 - k, MathUtils.clamp(weight, 0.0f, 1.0f));
            }
            return mesh.vertices.size - 2;
        }
        return -1;
    }

    @Override
    public final void removeEdge(int edge) {
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        if (meshAttachmentModel.isHullEdge(edge)) {
            int[] edgeVertices = meshAttachmentModel.getEdgeVertices(edge);
            int triangle = meshAttachmentModel.findTriangleWithEdge(edgeVertices[0], edgeVertices[1]);
            IntArray hullPath = meshAttachmentModel.findReplacementHullPath(triangle, edgeVertices[0], edgeVertices[1]);
            if (hullPath != null) {
                UndoManager.beginGroup();
                UndoManager.record(this.syncAction);
                UndoManager.record(this.activeTarget);
                UndoManager.record(meshAttachmentModel.vertices);
                UndoManager.record(meshAttachmentModel.edges);
                UndoManager.record(meshAttachmentModel.regionUvs);
                UndoManager.record(meshAttachmentModel.weights.weights);
                for (MeshAttachmentModel linkedMesh : meshAttachmentModel.linkedMeshes) {
                    UndoManager.record(linkedMesh);
                }
                int hullVertex = edgeVertices[1];
                if (edgeVertices[0] == 0 && edgeVertices[1] == meshAttachmentModel.hullLength - 2) {
                    hullVertex = 0;
                    int[] pathItems = hullPath.items;
                    int lastIndex = hullPath.size - 1;
                    int half = hullPath.size / 2;
                    for (int j = 0; j < half; ++j) {
                        int mirrorIndex = lastIndex - j;
                        int swap = pathItems[j];
                        pathItems[j] = pathItems[mirrorIndex];
                        pathItems[mirrorIndex] = swap;
                    }
                }
                meshAttachmentModel.insertIntoHull(hullPath, hullVertex);
                meshAttachmentModel.removeEdge(edge);
                this.updateMesh();
                EditorGlobals.editor.selectionMgr.clear();
            }
            return;
        }
        super.removeEdge(edge);
        UndoManager.record(this.syncAction);
    }
}

