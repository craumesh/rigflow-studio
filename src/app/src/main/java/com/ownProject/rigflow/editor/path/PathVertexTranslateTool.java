package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.tool.PathVertexEdits;
import com.ownProject.rigflow.editor.tool.SelectionFilter;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.tool.VertexTranslateTool;

public final class PathVertexTranslateTool extends VertexTranslateTool implements SelectionFilter {
    public PathVertexTranslateTool() {
        super(TransformToolType.TRANSLATE, PathAttachmentModel.class);
    }

    @Override
    public boolean onDragStart() {
        if (!super.onDragStart()) {
            return false;
        }
        Array<VertexSelection> states = this.dragVertices;
        stateLoop: for (int j = states.size - 1; j >= 0; --j) {
            VertexSelection transformState = states.get(j);
            int handleIndex = transformState.vertexIndex % 6;
            int anchorIndex;
            if (handleIndex == 2) {
                for (anchorIndex = states.size - 1; anchorIndex >= 0; --anchorIndex) {
                    VertexSelection other = states.get(anchorIndex);
                    if (other.vertexIndex != transformState.vertexIndex - 2 && other.vertexIndex != transformState.vertexIndex + 2) continue;
                    states.removeIndex(anchorIndex);
                    if (anchorIndex >= j) continue;
                    --j;
                }
                continue;
            }
            anchorIndex = transformState.vertexIndex - handleIndex + 2;
            handleIndex = transformState.vertexIndex + (handleIndex == 0 ? 4 : -4);
            for (int k = states.size - 1; k >= 0; --k) {
                VertexSelection opposite = states.get(k);
                if (opposite.vertexIndex != handleIndex) continue;
                states.removeIndex(k);
                if (k < j) {
                    --j;
                }
                states.removeIndex(j);
                for (k = states.size - 1; k >= 0; --k) {
                    if (states.get(k).vertexIndex == anchorIndex) continue stateLoop;
                }
                transformState = new VertexSelection(transformState);
                transformState.vertexIndex = anchorIndex;
                states.add(transformState);
                continue stateLoop;
            }
        }
        return true;
    }

    @Override
    public void translateVertex(VertexAttachmentModel vertexAttachmentModel, int vertexIndex, float x, float y) {
        super.moveVertex(vertexAttachmentModel, vertexIndex, x, y);
    }

    @Override
    public void moveVertex(VertexAttachmentModel vertexAttachmentModel, int vertexIndex, float x, float y) {
        PathVertexEdits.translatePathVertex(this, vertexAttachmentModel, vertexIndex, x, y);
    }
}

