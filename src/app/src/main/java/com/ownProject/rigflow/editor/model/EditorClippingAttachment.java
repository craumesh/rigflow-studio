package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;

public final class EditorClippingAttachment extends ClippingAttachment implements AttachmentModelSource {
    private ClippingAttachmentModel clippingAttachmentModel;

    public EditorClippingAttachment(ClippingAttachmentModel clipping) {
        super("");
        this.clippingAttachmentModel = clipping;
    }

    @Override
    public AttachmentModel getAttachmentModel() {
        return this.clippingAttachmentModel;
    }

    @Override
    public void computeWorldVertices(Slot slot, int start, int length, float[] worldVertices, int worldOffset, int stride) {
        RenderPassContext.syncSlotDeform(slot, this.clippingAttachmentModel.weights.floatItems, EditorGlobals.editor.animateMode);
        super.computeWorldVertices(slot, start, length, worldVertices, worldOffset, stride);
    }
}

