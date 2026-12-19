package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.attachment.PointAttachment;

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

