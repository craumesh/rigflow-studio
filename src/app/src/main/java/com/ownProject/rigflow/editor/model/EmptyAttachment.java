package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.attachment.Attachment;

public final class EmptyAttachment extends Attachment implements AttachmentModelSource {
    final EmptyAttachmentModel emptyAttachmentModel;

    public EmptyAttachment(EmptyAttachmentModel emptyAttachmentModel) {
        super("[none]");
        this.emptyAttachmentModel = emptyAttachmentModel;
    }

    @Override
    public AttachmentModel getAttachmentModel() {
        return this.emptyAttachmentModel.placeholder;
    }

    @Override
    public Attachment copy() {
        return new EmptyAttachment(this.emptyAttachmentModel);
    }
}

