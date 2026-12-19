package org.rigflow.editor.model;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.Slot;
import org.rigflow.editor.runtime.attachment.BoundingBoxAttachment;

public final class EditorBoundingBoxAttachment extends BoundingBoxAttachment implements AttachmentModelSource {
    private BoundingBoxAttachmentModel boundingBoxAttachmentModel;

    public EditorBoundingBoxAttachment(BoundingBoxAttachmentModel boundingBox) {
        super("");
        this.boundingBoxAttachmentModel = boundingBox;
    }

    @Override
    public AttachmentModel getAttachmentModel() {
        return this.boundingBoxAttachmentModel;
    }

    @Override
    public void computeWorldVertices(Slot slot, int startIndex, int vertexCount, float[] worldVertices, int worldOffset, int vertexStride) {
        RenderPassContext.syncSlotDeform(slot, this.boundingBoxAttachmentModel.weights.floatItems, EditorGlobals.editor.animateMode);
        super.computeWorldVertices(slot, startIndex, vertexCount, worldVertices, worldOffset, vertexStride);
    }
}

