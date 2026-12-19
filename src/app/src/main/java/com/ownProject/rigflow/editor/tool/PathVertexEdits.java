package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntSet;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.CubicBezierStepper;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathVertexEdits {
    public static void translatePathVertex(SelectionFilter filter, VertexAttachmentModel vertexAttachmentModel, int vertexIndex, float deltaX, float deltaY) {
        FloatArray vertices = vertexAttachmentModel.vertices;
        int handleOffset = vertexIndex % 6;
        if (handleOffset != 2 && EditorGlobals.isShiftDown()) {
            int anchorIndex = vertexIndex - handleOffset + 2;
            float anchorX = vertices.get(anchorIndex);
            float anchorY = vertices.get(anchorIndex + 1);
            float handleX = vertices.get(vertexIndex);
            float handleY = vertices.get(vertexIndex + 1);
            float handleLength = EditorGlobals.tempVec2(anchorX, anchorY).dst(handleX + deltaX, handleY + deltaY);
            EditorGlobals.tempVec2(handleLength, 0.0f).rotateRad((float)Math.atan2(anchorY - handleY, anchorX - handleX) + (float)Math.PI);
            filter.translateVertex(vertexAttachmentModel, vertexIndex, anchorX + EditorGlobals.tempVec2A.x - handleX, anchorY + EditorGlobals.tempVec2A.y - handleY);
            return;
        }
        filter.translateVertex(vertexAttachmentModel, vertexIndex, deltaX, deltaY);
        if (handleOffset == 2) {
            filter.translateVertex(vertexAttachmentModel, vertexIndex - 2, deltaX, deltaY);
            filter.translateVertex(vertexAttachmentModel, vertexIndex + 2, deltaX, deltaY);
            return;
        }
        if (!EditorGlobals.isAltDown()) {
            int centerIndex = vertexIndex - handleOffset + 2;
            float centerX = vertices.get(centerIndex);
            float centerY = vertices.get(centerIndex + 1);
            float prevX = vertices.get(centerIndex - 2);
            float prevY = vertices.get(centerIndex - 1);
            if (centerIndex - 2 == vertexIndex) {
                prevX += deltaX;
                prevY += deltaY;
            }
            float nextX = vertices.get(centerIndex + 2);
            float nextY = vertices.get(centerIndex + 3);
            if (centerIndex + 2 == vertexIndex) {
                nextX += deltaX;
                nextY += deltaY;
            }
            if (handleOffset == 0) {
                double dx = centerX - nextX;
                double dy = centerY - nextY;
                double length = Math.sqrt(dx * dx + dy * dy);
                double angle = Math.atan2(centerY - prevY, centerX - prevX);
                double offsetX = length * Math.cos(angle);
                double offsetY = length * Math.sin(angle);
                filter.translateVertex(vertexAttachmentModel, centerIndex + 2, (float)(centerX + offsetX - nextX), (float)(centerY + offsetY - nextY));
            } else {
                double prevDx = centerX - prevX;
                double prevDy = centerY - prevY;
                double prevLength = Math.sqrt(prevDx * prevDx + prevDy * prevDy);
                double prevAngle = Math.atan2(centerY - nextY, centerX - nextX);
                double prevOffsetX = prevLength * Math.cos(prevAngle);
                double prevOffsetY = prevLength * Math.sin(prevAngle);
                filter.translateVertex(vertexAttachmentModel, centerIndex - 2, (float)(centerX + prevOffsetX - prevX), (float)(centerY + prevOffsetY - prevY));
            }
        }
    }

    public static void deletePathVertices(VertexAttachmentModel vertexAttachmentModel, IntArray vertexIndices) {
        UndoManager.record(vertexAttachmentModel);
        UndoManager.record(vertexAttachmentModel.vertices);
        UndoManager.record(vertexAttachmentModel.edges);
        UndoManager.record(vertexAttachmentModel.weights.weights);
        IntSet anchorSet = new IntSet();
        int count = vertexIndices.size;
        for (int index = 0; index < count; ++index) {
            int selectedIndex = vertexIndices.get(index);
            anchorSet.add(selectedIndex - selectedIndex % 6 + 2);
        }
        IntArray anchorIndices = anchorSet.iterator().toArray();
        // Ascending, as libGDX's old IntSet iterated small indices; its 1.14 hashing scrambles the order, which
        // decides which points survive the two-point minimum and how a closed path is rejoined.
        anchorIndices.sort();
        int anchorCount = anchorIndices.size;
        for (int index = 0; index < anchorCount; ++index) {
            if (vertexAttachmentModel.hullLength <= 12) {
                return;
            }
            int vertexIndex = anchorIndices.get(index);
            int prevAnchor = vertexIndex - 6;
            int nextAnchor = vertexIndex + 6;
            if (prevAnchor >= 0 && nextAnchor < vertexAttachmentModel.vertices.size) {
                vertexAttachmentModel.addEdge(prevAnchor, nextAnchor);
            } else if (((PathAttachmentModel)vertexAttachmentModel).closed) {
                if (vertexIndex == 2) {
                    vertexAttachmentModel.addEdge(vertexAttachmentModel.vertices.size - 4, 8);
                } else if (vertexIndex == vertexAttachmentModel.vertices.size - 4) {
                    vertexAttachmentModel.addEdge(vertexAttachmentModel.vertices.size - 10, 2);
                }
            }
            vertexAttachmentModel.hullLength -= 6;
            vertexAttachmentModel.removeVertex(vertexIndex);
            for (int k = 0; k < anchorCount; ++k) {
                if (anchorIndices.get(k) < vertexIndex) continue;
                anchorIndices.incr(k, -6);
            }
        }
    }

    public static int insertPathVertex(VertexAttachmentModel vertexAttachmentModel, int edgeIndex, float x, float y) {
        Vector2 localPos = Editor.worldToLocal(vertexAttachmentModel.slot.bone, new Vector2(x, y));
        float localX = localPos.x;
        float localY = localPos.y;
        int[] edgeVertices = vertexAttachmentModel.getEdgeVertices(edgeIndex);
        int startIndex = edgeVertices[0];
        int endIndex = edgeVertices[1];
        int insertIndex = endIndex == 2 ? startIndex + 6 : endIndex;
        UndoManager.record(vertexAttachmentModel.vertices);
        UndoManager.record(vertexAttachmentModel.edges);
        UndoManager.record(vertexAttachmentModel);
        UndoManager.record(vertexAttachmentModel.weights.weights);
        float[] vertices = vertexAttachmentModel.vertices.items;
        float startX = vertexAttachmentModel.vertices.items[startIndex];
        float startY = vertices[startIndex + 1];
        float startHandleX = vertices[startIndex + 2];
        float startHandleY = vertices[startIndex + 3];
        float endHandleX = vertices[endIndex - 2];
        float endHandleY = vertices[endIndex - 1];
        float endX = vertices[endIndex];
        float endY = vertices[endIndex + 1];
        EditorGlobals.bezierStepper.init(startX, startY, startHandleX, startHandleY, endHandleX, endHandleY, endX, endY, 512);
        float t = EditorGlobals.bezierStepper.findNearestT(localX, localY);
        float[] split = CubicBezierStepper.split(startX, startY, startHandleX, startHandleY, endHandleX, endHandleY, endX, endY, t);
        float[] vertexItems = vertexAttachmentModel.vertices.items;
        float newStartHandleX = split[2];
        float newStartHandleY = split[3];
        vertexAttachmentModel.weights.translateSetupVertex(startIndex + 2, newStartHandleX - vertexItems[startIndex + 2], newStartHandleY - vertexItems[startIndex + 3], vertexAttachmentModel.slot.bone);
        float newEndHandleX = split[12];
        float newEndHandleY = split[13];
        vertexAttachmentModel.weights.translateSetupVertex(endIndex - 2, newEndHandleX - vertexItems[endIndex - 2], newEndHandleY - vertexItems[endIndex - 1], vertexAttachmentModel.slot.bone);
        WeightedVertexData beforeWeights = vertexAttachmentModel.weights.insertVertex(insertIndex - 2, split[4], split[5]);
        WeightedVertexData insertedWeights = vertexAttachmentModel.weights.insertVertex(insertIndex, split[6], split[7]);
        WeightedVertexData afterWeights = vertexAttachmentModel.weights.insertVertex(insertIndex + 2, split[10], split[11]);
        vertexAttachmentModel.insertVertex(insertIndex, localX, localY);
        if (startIndex >= insertIndex) {
            startIndex += 6;
        }
        if (endIndex >= insertIndex) {
            endIndex += 6;
        }
        vertexAttachmentModel.hullLength += 6;
        int edgeCount = vertexAttachmentModel.edges.size;
        for (int j = 0; j < edgeCount; ++j) {
            if (vertexAttachmentModel.edges.get(j) < insertIndex) continue;
            vertexAttachmentModel.edges.incr(j, 6);
        }
        vertexAttachmentModel.removeEdge(edgeIndex);
        vertexAttachmentModel.addEdge(startIndex, insertIndex);
        vertexAttachmentModel.addEdge(insertIndex, endIndex);
        WeightedVertexData startWeights = vertexAttachmentModel.weights.weights.get(startIndex / 2);
        WeightedVertexData endWeights = vertexAttachmentModel.weights.weights.get(endIndex / 2);
        for (int j = vertexAttachmentModel.weights.bones.size - 1; j >= 0; --j) {
            int boneIndex = insertedWeights.floatItems.size - 1 - j;
            float startWeight = startWeights.floatItems.get(boneIndex);
            float endWeight = endWeights.floatItems.get(boneIndex);
            float weight = MathUtils.clamp(Interpolation.linear.apply(startWeight, endWeight, t), 0.0f, 1.0f);
            int weightIndex = insertedWeights.floatItems.size - 1 - j;
            insertedWeights.floatItems.set(weightIndex, weight);
            afterWeights.floatItems.set(weightIndex, weight);
            beforeWeights.floatItems.set(weightIndex, weight);
        }
        return insertIndex;
    }
}

