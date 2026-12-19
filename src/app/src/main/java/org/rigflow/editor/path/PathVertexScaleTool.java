package org.rigflow.editor.path;

import org.rigflow.editor.model.PathAttachmentModel;
import org.rigflow.editor.model.VertexAttachmentModel;
import org.rigflow.editor.tool.PathVertexEdits;
import org.rigflow.editor.tool.SelectionFilter;
import org.rigflow.editor.tool.VertexScaleTool;

public final class PathVertexScaleTool extends VertexScaleTool implements SelectionFilter {
    public PathVertexScaleTool() {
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

