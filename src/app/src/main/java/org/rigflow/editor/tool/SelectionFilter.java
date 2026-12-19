package org.rigflow.editor.tool;

import org.rigflow.editor.model.VertexAttachmentModel;

public interface SelectionFilter {
    void translateVertex(VertexAttachmentModel vertexAttachmentModel, int vertexIndex, float x, float y);
}

