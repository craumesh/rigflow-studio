package org.rigflow.editor.path;

import org.rigflow.editor.action.VertexRotateTool;
import org.rigflow.editor.model.PathAttachmentModel;
import org.rigflow.editor.model.VertexAttachmentModel;
import org.rigflow.editor.tool.PathVertexEdits;
import org.rigflow.editor.tool.SelectionFilter;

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

