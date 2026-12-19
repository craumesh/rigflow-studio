package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;

public class PathAttachmentModel extends VertexAttachmentModel {
    public static final Color defaultColor = new Color(1.0f, 0.5f, 0.0f, 1.0f);
    @ModelField(id=2201, group="setup")
    public boolean closed;
    @ModelField(id=2202, group="setup")
    public boolean constantSpeed = true;
    @ModelField(id=9201, group="legacy")
    @Deprecated
    public float legacyLength;
    @ModelField(id=2203, group="setup")
    public float[] lengths;
    public float[] computedLengths;
    public final EditorPathAttachment runtimeAttachment = new EditorPathAttachment(this);
    public final EditorPathConstraintAdapter samplingConstraint = new EditorPathConstraintAdapter(null, new MutablePathConstraintData());

    public PathAttachmentModel() {
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color = new Color(defaultColor);
    }

    public PathAttachmentModel(PathAttachmentModel path, SkeletonModel skeletonModel) {
        super(path, skeletonModel);
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color = new Color(defaultColor);
        this.closed = path.closed;
        this.constantSpeed = path.constantSpeed;
        this.lengths = new float[path.lengths.length];
        EditorGlobals.arrayCopy(path.lengths, 0, this.lengths, 0, path.lengths.length);
    }

    @Override
    public void normalizeLoaded() {
        super.normalizeLoaded();
        int vertexCount = this.vertices.size;
        if (this.lengths == null || this.lengths.length != vertexCount / 6) {
            this.lengths = new float[vertexCount / 6];
        }
    }

    public void syncPathAttachment() {
        this.weights.update();
        this.runtimeAttachment.bones = this.weights.runtimeBones.items;
        this.runtimeAttachment.vertices = this.weights.runtimeVertices.items;
        this.runtimeAttachment.worldVerticesLength = this.vertices.size;
        this.runtimeAttachment.closed = this.closed;
        this.runtimeAttachment.constantSpeed = this.constantSpeed;
        this.runtimeAttachment.lengths = this.lengths;
    }

    @Override
    public void updateAttachment() {
        super.updateAttachment();
        this.syncPathAttachment();
        int vertexCount = this.runtimeAttachment.worldVerticesLength;
        float[] worldVertices = this.worldVertices.setSize(vertexCount + 4);
        this.worldVertices.size -= 4;
        if (!EditorGlobals.editor.animateMode) {
            if (vertexCount > 0) {
                this.runtimeAttachment.computeWorldVertices(this.slot.runtimeSlot, 0, vertexCount, worldVertices, 0, 2);
                this.runtimeAttachment.computeWorldVertices(this.slot.runtimeSlot, 0, 2, worldVertices, vertexCount, 2);
                worldVertices[(vertexCount += 4) - 2] = worldVertices[0];
                worldVertices[vertexCount - 1] = worldVertices[1];
            }
            if (this.lengths == null || this.lengths.length != vertexCount / 6) {
                this.lengths = new float[vertexCount / 6];
            }
            this.computeCurveLengths(worldVertices, vertexCount, this.lengths);
            float[] pathLengths = this.lengths;
            this.runtimeAttachment.lengths = pathLengths;
            if (vertexCount > 0) {
                vertexCount -= 4;
            }
        }
        if (vertexCount > 0) {
            this.runtimeAttachment.computeWorldVertices(this.slot.runtimeSlot, 0, vertexCount, worldVertices, 0, 2);
            this.runtimeAttachment.computeWorldVertices(this.slot.runtimeSlot, 0, 2, worldVertices, vertexCount, 2);
        }
        float[] vertices = this.vertices.items;
        Matrix3 matrix3;
        try {
            matrix3 = EditorGlobals.tempMatrix3.set(this.slot.bone.getWorldMatrix()).inv();
        }
        catch (GdxRuntimeException e) {
            matrix3 = EditorGlobals.tempMatrix3;
        }
        int count = this.vertices.size;
        for (int j = 0; j < count; j += 2) {
            Vector2 point = EditorGlobals.setTempVec2D(worldVertices[j], worldVertices[j + 1]).mul(matrix3);
            vertices[j] = point.x;
            vertices[j + 1] = point.y;
        }
    }

    public boolean hasEnoughVertices() {
        return this.vertices.size >= 4;
    }

    @Override
    public Vector2 getCenter(Vector2 out) {
        if (this.worldVertices.isEmpty()) {
            out.set(0.0f, 0.0f);
        } else {
            out.set(this.worldVertices.get(2), this.worldVertices.get(3));
        }
        return out;
    }

    @Override
    public VertexAttachment getAttachment() {
        return this.runtimeAttachment;
    }

    public float getTotalLength() {
        float[] curveLengths;
        int lastIndex;
        if (EditorGlobals.editor.animateMode) {
            curveLengths = this.computedLengths;
            lastIndex = this.worldVertices.size + 4;
            if (curveLengths == null || curveLengths.length < lastIndex / 6) {
                this.computedLengths = curveLengths = new float[lastIndex / 6];
            }
            float[] worldVertices = this.worldVertices.items;
            this.worldVertices.items[lastIndex - 2] = worldVertices[0];
            worldVertices[lastIndex - 1] = worldVertices[1];
            this.computeCurveLengths(worldVertices, lastIndex, curveLengths);
            lastIndex = lastIndex / 6 - 1;
        } else {
            curveLengths = this.lengths;
            lastIndex = this.lengths.length - 1;
        }
        if (!this.closed) {
            --lastIndex;
        }
        if (lastIndex < 0) {
            return 0.0f;
        }
        return curveLengths[lastIndex];
    }

    @Override
    public float getHitDistance(Vector2 point) {
        float px = point.x;
        float py = point.y;
        float[] worldVertices = this.worldVertices.items;
        float minDistance = Integer.MAX_VALUE;
        float x1 = worldVertices[2];
        float y1 = worldVertices[3];
        int count = this.worldVertices.size - 6;
        for (int j = 4; j < count; j += 6) {
            float cx1 = worldVertices[j];
            float cy1 = worldVertices[j + 1];
            float cx2 = worldVertices[j + 2];
            float cy2 = worldVertices[j + 3];
            float x2 = worldVertices[j + 4];
            float y2 = worldVertices[j + 5];
            EditorGlobals.bezierStepper.init(x1, y1, cx1, cy1, cx2, cy2, x2, y2, 15);
            minDistance = Math.min(minDistance, EditorGlobals.bezierStepper.distanceTo(px, py));
            x1 = x2;
            y1 = y2;
        }
        if (this.closed) {
            EditorGlobals.bezierStepper.initFromVertices(worldVertices, this.vertices.size - 4, 2, 15);
            minDistance = Math.min(minDistance, EditorGlobals.bezierStepper.distanceTo(px, py));
        }
        return minDistance;
    }

    @Override
    public void addVertex(float x, float y) {
        this.vertices.add(0.0f);
        this.vertices.add(0.0f);
        this.vertices.add(x);
        this.vertices.add(y);
        this.vertices.add(0.0f);
        this.vertices.add(0.0f);
    }

    @Override
    public void insertVertex(int vertexIndex, float x, float y) {
        int insertIndex = vertexIndex - 2;
        this.vertices.insert(insertIndex, 0.0f);
        this.vertices.insert(insertIndex, 0.0f);
        this.vertices.insert(insertIndex, y);
        this.vertices.insert(insertIndex, x);
        this.vertices.insert(insertIndex, 0.0f);
        this.vertices.insert(insertIndex, 0.0f);
    }

    @Override
    public void removeVertexCoords(int index) {
        this.vertices.removeIndex(index + 3);
        this.vertices.removeIndex(index + 2);
        this.vertices.removeIndex(index + 1);
        this.vertices.removeIndex(index);
        this.vertices.removeIndex(index - 1);
        this.vertices.removeIndex(index - 2);
    }

    @Override
    public void removeVertex(int index) {
        if (index % 6 != 2) {
            throw new IllegalArgumentException("vertex " + index);
        }
        this.weights.removeVertexWeight(index + 2);
        this.weights.removeVertexWeight(index);
        this.weights.removeVertexWeight(index - 2);
        this.removeVertexCoords(index);
        this.removeVertexEdges(index, false);
        int edgeCount = this.edges.size;
        for (int j = 0; j < edgeCount; ++j) {
            if (this.edges.get(j) < index) continue;
            this.edges.incr(j, -6);
        }
        this.weights.removeDeformVertex(index + 2);
        this.weights.removeDeformVertex(index);
        this.weights.removeDeformVertex(index - 2);
    }

    @Override
    public int findEdge(int fromIndex, int toIndex) {
        if (fromIndex % 2 != 0) {
            throw new IllegalArgumentException("from " + fromIndex);
        }
        if (toIndex % 2 != 0) {
            throw new IllegalArgumentException("to " + toIndex);
        }
        for (int j = this.edges.size - 2; j >= 0; j -= 2) {
            int edgeFrom = this.edges.get(j);
            int edgeTo = this.edges.get(j + 1);
            if (edgeFrom != fromIndex || edgeTo != toIndex) continue;
            return j;
        }
        return -1;
    }

    @Override
    public int[] getEdgeVertices(int index) {
        if (index % 2 != 0) {
            throw new IllegalArgumentException("edge " + index);
        }
        int fromIndex = this.edges.get(index);
        int toIndex = this.edges.get(index + 1);
        return new int[]{fromIndex, toIndex};
    }

    @Override
    public boolean isHullEdge(int index) {
        return true;
    }

    @Override
    public void getConnectedVertices(int vertexIndex, IntArray intArray) {
        int anchorIndex = vertexIndex - vertexIndex % 6 + 2;
        if (anchorIndex >= 6) {
            this.add(anchorIndex - 6, vertexIndex, intArray);
            this.add(anchorIndex - 6 - 2, vertexIndex, intArray);
            this.add(anchorIndex - 6 + 2, vertexIndex, intArray);
        } else if (this.closed) {
            this.add(this.vertices.size - 4, vertexIndex, intArray);
            this.add(this.vertices.size - 4 - 2, vertexIndex, intArray);
            this.add(this.vertices.size - 4 + 2, vertexIndex, intArray);
        }
        if (anchorIndex <= this.vertices.size - 6) {
            this.add(anchorIndex + 6, vertexIndex, intArray);
            this.add(anchorIndex + 6 - 2, vertexIndex, intArray);
            this.add(anchorIndex + 6 + 2, vertexIndex, intArray);
        } else if (this.closed) {
            this.add(2, vertexIndex, intArray);
            this.add(0, vertexIndex, intArray);
            this.add(4, vertexIndex, intArray);
        }
    }

    private void add(int index, int excludedIndex, IntArray intArray) {
        if (index != excludedIndex) {
            intArray.add(index);
        }
    }

    public float[] computeCurveLengths(float[] vertices, int verticesLength, float[] curveLengths) {
        float length = 0.0f;
        float x1 = vertices[2];
        float y1 = vertices[3];
        verticesLength -= 4;
        int vertexIndex = 4;
        int curveIndex = 0;
        while (vertexIndex < verticesLength) {
            float cx1 = vertices[vertexIndex];
            float cy1 = vertices[vertexIndex + 1];
            float cx2 = vertices[vertexIndex + 2];
            float cy2 = vertices[vertexIndex + 3];
            float x2 = vertices[vertexIndex + 4];
            float y2 = vertices[vertexIndex + 5];
            float tmpx = (x1 - cx1 * 2.0f + cx2) * 0.1875f;
            float tmpy = (y1 - cy1 * 2.0f + cy2) * 0.1875f;
            cx2 = ((cx1 - cx2) * 3.0f - x1 + x2) * 0.09375f;
            cy2 = ((cy1 - cy2) * 3.0f - y1 + y2) * 0.09375f;
            float ddfx = tmpx * 2.0f + cx2;
            float ddfy = tmpy * 2.0f + cy2;
            x1 = (cx1 - x1) * 0.75f + tmpx + cx2 * 0.16666667f;
            y1 = (cy1 - y1) * 0.75f + tmpy + cy2 * 0.16666667f;
            float firstDx = x1;
            float firstDy = y1;
            length += (float)Math.sqrt(firstDx * firstDx + firstDy * firstDy);
            x1 += ddfx;
            y1 += ddfy;
            float secondDx = x1;
            float secondDy = y1;
            length += (float)Math.sqrt(secondDx * secondDx + secondDy * secondDy);
            float thirdDx = x1 += (ddfx += cx2);
            float thirdDy = y1 += (ddfy += cy2);
            length += (float)Math.sqrt(thirdDx * thirdDx + thirdDy * thirdDy);
            float fourthDx = x1 += ddfx + cx2;
            float fourthDy = y1 += ddfy + cy2;
            curveLengths[curveIndex] = length += (float)Math.sqrt(fourthDx * fourthDx + fourthDy * fourthDy);
            x1 = x2;
            y1 = y2;
            vertexIndex += 6;
            ++curveIndex;
        }
        return curveLengths;
    }

    public float[] computePositionAt(float position, PositionMode positionMode, boolean includeRotation) {
        this.samplingConstraint.setSlot(this.slot.runtimeSlot);
        this.samplingConstraint.position = position;
        float[] result = this.samplingConstraint.computeWorldPositions(this.runtimeAttachment, 1, includeRotation, positionMode == PositionMode.percent, false);
        if (includeRotation) {
            float[] floats = result;
            floats[2] = floats[2] * MathUtils.radiansToDegrees;
        }
        return result;
    }

    @Override
    public String getTypeName() {
        return "path";
    }
}

