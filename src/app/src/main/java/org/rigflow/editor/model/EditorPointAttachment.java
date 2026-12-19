package org.rigflow.editor.model;

import org.rigflow.editor.runtime.attachment.PointAttachment;

public final class EditorPointAttachment extends PointAttachment implements AttachmentModelSource {
    private PointAttachmentModel pointAttachmentModel;

    public EditorPointAttachment(PointAttachmentModel model) {
        super("");
        this.pointAttachmentModel = model;
    }

    @Override
    public AttachmentModel getAttachmentModel() {
        return this.pointAttachmentModel;
    }
}

