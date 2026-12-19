package com.ownProject.rigflow.editor.viewport;

import com.ownProject.rigflow.editor.model.AttachmentModel;

public final class AttachmentBoundsCache {
    public AttachmentModel attachmentModel;

    public int hashCode() {
        int hash = 1;
        hash = hash * 31 + this.attachmentModel.name.hashCode();
        hash = hash * 31 + (this.attachmentModel.skinPlaceholder == null ? 0 : this.attachmentModel.skinPlaceholder.hashCode());
        hash = hash * 31 + (this.attachmentModel.skin == null ? 0 : this.attachmentModel.skin.hashCode());
        hash = hash * 31 + this.attachmentModel.slot.hashCode();
        return hash;
    }

    public boolean equals(Object other) {
        if (other == null) {
            return false;
        }
        if (this == other) {
            return true;
        }
        AttachmentModel attachmentModel = ((AttachmentBoundsCache)other).attachmentModel;
        if (this.attachmentModel.slot != attachmentModel.slot) {
            return false;
        }
        if (this.attachmentModel.skin != attachmentModel.skin) {
            return false;
        }
        if (this.attachmentModel.skinPlaceholder != attachmentModel.skinPlaceholder) {
            return false;
        }
        if (this.attachmentModel.isSkinPlaceholder() != attachmentModel.isSkinPlaceholder()) {
            return false;
        }
        return this.attachmentModel.name.equals(attachmentModel.name);
    }
}

