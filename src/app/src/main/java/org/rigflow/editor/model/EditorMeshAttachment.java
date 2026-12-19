package org.rigflow.editor.model;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.Slot;
import org.rigflow.editor.runtime.attachment.MeshAttachment;

public final class EditorMeshAttachment extends MeshAttachment implements AttachmentModelSource {
    private MeshAttachmentModel meshAttachmentModel;

    public EditorMeshAttachment(MeshAttachmentModel mesh) {
        super("");
        this.meshAttachmentModel = mesh;
        this.setRegion(new TextureRegion());
    }

    @Override
    public AttachmentModel getAttachmentModel() {
        return this.meshAttachmentModel;
    }

    @Override
    public void computeWorldVertices(Slot slot, int start, int length, float[] worldVertices, int worldOffset, int stride) {
        RenderPassContext.syncSlotDeform(slot, this.meshAttachmentModel.weights.floatItems, EditorGlobals.editor.animateMode);
        super.computeWorldVertices(slot, start, length, worldVertices, worldOffset, stride);
    }
}

