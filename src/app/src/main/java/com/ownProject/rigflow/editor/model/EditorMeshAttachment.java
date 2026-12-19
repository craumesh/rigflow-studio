package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;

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

