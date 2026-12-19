package com.ownProject.rigflow.editor.path;

import com.ownProject.rigflow.editor.action.VertexRotateTool;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.PathVertexEdits;
import com.ownProject.rigflow.editor.tool.SelectionFilter;

public final class PathVertexRotateTool extends VertexRotateTool implements SelectionFilter {
    public PathVertexRotateTool() {
        super(PathAttachmentModel.class);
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

