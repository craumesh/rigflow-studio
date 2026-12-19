package com.ownProject.rigflow.editor.viewport;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;

public final class AttachmentLabelWidget extends ViewportItemLabelWidget {
    AttachmentModel attachmentModel;

    public AttachmentLabelWidget() {
        super(EditorGlobals.skin, null, "attachmentlabel");
    }

    @Override
    protected void onHoverEnter() {
        this.highlightAndSetHover(this.attachmentModel, "over", this.attachmentModel);
    }

    public void setAttachmentModel(AttachmentModel attachment) {
        this.attachmentModel = attachment;
        this.nameLabel.setText((attachment == null ? "" : attachment.name));
        this.iconWidget.setDrawable(attachment == null ? null : EditorGlobals.getAttachmentIcon(attachment, false));
    }
}
