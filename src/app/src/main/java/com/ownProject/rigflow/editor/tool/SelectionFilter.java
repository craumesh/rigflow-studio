package com.ownProject.rigflow.editor.tool;

import com.ownProject.rigflow.editor.model.VertexAttachmentModel;

public interface SelectionFilter {
    void translateVertex(VertexAttachmentModel vertexAttachmentModel, int vertexIndex, float x, float y);
}

