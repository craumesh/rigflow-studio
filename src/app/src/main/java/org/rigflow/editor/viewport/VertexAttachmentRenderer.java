package org.rigflow.editor.viewport;

import com.badlogic.gdx.math.Vector2;
import org.rigflow.editor.model.VertexAttachmentModel;

public class VertexAttachmentRenderer extends ViewportToolRenderer {
    float[] worldVertices;

    @Override
    public final void setAttachment(VertexAttachmentModel vertexAttachmentModel) {
        super.setAttachment(vertexAttachmentModel);
        this.worldVertices = vertexAttachmentModel.worldVertices.items;
    }

    @Override
    public final Vector2 getVertexPosition(int vertexIndex, Vector2 outPos) {
        return outPos.set(this.worldVertices[vertexIndex], this.worldVertices[vertexIndex + 1]);
    }
}

