package org.rigflow.editor.model;

/** A runtime attachment that knows the editor attachment model it was made from. */
public interface AttachmentModelSource {
    AttachmentModel getAttachmentModel();
}

