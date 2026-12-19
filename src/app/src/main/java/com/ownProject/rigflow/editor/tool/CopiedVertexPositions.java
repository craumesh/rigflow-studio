package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;

public final class CopiedVertexPositions {
    final VertexAttachmentModel vertexAttachmentModel;
    public final IntArray vertexIndices = new IntArray();
    final FloatArray localVertices = new FloatArray();
    final FloatArray worldVertices = new FloatArray();

    public CopiedVertexPositions(VertexAttachmentModel attachment, Array<VertexSelection> selectedVertices) {
        this.vertexAttachmentModel = attachment;
        int selectionCount = selectedVertices.size;
        selectionLoop: for (int j = 0; j < selectionCount; ++j) {
            VertexSelection transformState = selectedVertices.get(j);
            if (transformState.vertexAttachmentModel != attachment) continue;
            int vertexIndex = transformState.vertexIndex;
            int existingCount = this.vertexIndices.size;
            for (int k = 0; k < existingCount; ++k) {
                if (this.vertexIndices.get(k) == vertexIndex) continue selectionLoop;
            }
            this.vertexIndices.add(vertexIndex);
            float localX = attachment.vertices.get(vertexIndex);
            float localY = attachment.vertices.get(vertexIndex + 1);
            this.localVertices.add(localX);
            this.localVertices.add(localY);
            Vector2 worldPos = attachment.toWorld(EditorGlobals.tempVec2(localX, localY));
            this.worldVertices.add(worldPos.x);
            this.worldVertices.add(worldPos.y);
        }
    }

    public boolean pasteTo(VertexAttachmentModel attachment, Array<VertexSelection> selectedVertices) {
        IntArray targetIndices = new IntArray();
        int selectionCount = selectedVertices.size;
        selectionLoop: for (int j = 0; j < selectionCount; ++j) {
            VertexSelection transformState = selectedVertices.get(j);
            if (transformState.vertexAttachmentModel != attachment) continue;
            int targetIndex = transformState.vertexIndex;
            int existingCount = targetIndices.size;
            for (int k = 0; k < existingCount; ++k) {
                if (targetIndices.get(k) == targetIndex) continue selectionLoop;
            }
            targetIndices.add(targetIndex);
        }
        if (this.vertexAttachmentModel != attachment && targetIndices.isEmpty()) {
            int maxIndex = 0;
            int vertexCount = this.vertexIndices.size;
            for (int j = 0; j < vertexCount; ++j) {
                maxIndex = Math.max(maxIndex, this.vertexIndices.get(j));
            }
            if (maxIndex < attachment.vertices.size) {
                targetIndices.addAll(this.vertexIndices);
            } else if (targetIndices.size == this.vertexIndices.size << 1) {
                int coordCount = attachment.vertices.size;
                for (int j = 0; j < coordCount; j += 2) {
                    targetIndices.add(j);
                }
            }
        }
        boolean modified = false;
        if (targetIndices.size == this.vertexIndices.size) {
            int coordOffset = 0;
            int targetCount = targetIndices.size;
            for (int j = 0; j < targetCount; ++j) {
                int vertexIndex = targetIndices.get(j);
                float targetX;
                float targetY;
                if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                    Vector2 localPos = attachment.toLocal(EditorGlobals.tempVec2(this.worldVertices.get(coordOffset), this.worldVertices.get(coordOffset + 1)));
                    targetX = localPos.x;
                    targetY = localPos.y;
                } else {
                    targetX = this.localVertices.get(coordOffset);
                    targetY = this.localVertices.get(coordOffset + 1);
                }
                float deltaX = targetX - attachment.vertices.get(vertexIndex);
                float deltaY = targetY - attachment.vertices.get(vertexIndex + 1);
                if (!EditorGlobals.isEqual(deltaX, 0.0f, 1.0E-4f) || !EditorGlobals.isEqual(deltaY, 0.0f, 1.0E-4f)) {
                    modified = true;
                    attachment.moveVertex(vertexIndex, deltaX, deltaY);
                }
                coordOffset += 2;
            }
        } else if (this.vertexAttachmentModel == attachment) {
            int coordOffset = 0;
            int vertexCount = this.vertexIndices.size;
            for (int j = 0; j < vertexCount; ++j) {
                int vertexIndex = this.vertexIndices.get(j);
                if (vertexIndex < attachment.vertices.size) {
                    float targetX;
                    float targetY;
                    if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                        Vector2 localPos = attachment.toLocal(EditorGlobals.tempVec2(this.worldVertices.get(coordOffset), this.worldVertices.get(coordOffset + 1)));
                        targetX = localPos.x;
                        targetY = localPos.y;
                    } else {
                        targetX = this.localVertices.get(coordOffset);
                        targetY = this.localVertices.get(coordOffset + 1);
                    }
                    float deltaX = targetX - attachment.vertices.get(vertexIndex);
                    float deltaY = targetY - attachment.vertices.get(vertexIndex + 1);
                    if (!EditorGlobals.isEqual(deltaX, 0.0f, 1.0E-4f) || !EditorGlobals.isEqual(deltaY, 0.0f, 1.0E-4f)) {
                        modified = true;
                        attachment.moveVertex(vertexIndex, deltaX, deltaY);
                    }
                }
                coordOffset += 2;
            }
        } else {
            return false;
        }
        attachment.updateAttachment();
        return modified;
    }
}

