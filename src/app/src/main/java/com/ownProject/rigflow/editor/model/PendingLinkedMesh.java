package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.attachment.Attachment;

public final class PendingLinkedMesh {
    public MeshAttachmentModel meshAttachmentModel;
    public Attachment attachment;

    public PendingLinkedMesh(MeshAttachmentModel mesh, Attachment attachment) {
        this.meshAttachmentModel = mesh;
        this.attachment = attachment;
    }
}

