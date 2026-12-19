package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;

public final class EditorPathAttachment extends PathAttachment implements AttachmentModelSource {
    private PathAttachmentModel pathAttachmentModel;

    public EditorPathAttachment(PathAttachmentModel path) {
        super("");
        this.pathAttachmentModel = path;
    }

    @Override
    public AttachmentModel getAttachmentModel() {
        return this.pathAttachmentModel;
    }

    @Override
    public void computeWorldVertices(Slot slot, int start, int length, float[] worldVertices, int worldOffset, int stride) {
        RenderPassContext.syncSlotDeform(slot, this.pathAttachmentModel.weights.floatItems, EditorGlobals.editor.animateMode);
        super.computeWorldVertices(slot, start, length, worldVertices, worldOffset, stride);
    }
}

