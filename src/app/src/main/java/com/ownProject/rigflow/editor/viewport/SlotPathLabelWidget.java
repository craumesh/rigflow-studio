package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.SlotModel;

public final class SlotPathLabelWidget extends ViewportItemLabelWidget {
    private SlotModel slotModel;
    AttachmentModel attachmentModel;

    public SlotPathLabelWidget() {
        super(EditorGlobals.skin, null, "slotpathlabel");
    }

    @Override
    protected void onHoverEnter() {
        this.highlightAndSetHover(this.attachmentModel, "over", this.attachmentModel);
    }

    @Override
    public void act(float delta) {
        AttachmentModel attachment = this.slotModel.getResolvedAttachment();
        if (!(attachment instanceof PathAttachmentModel)) {
            attachment = null;
        }
        if (attachment != this.attachmentModel) {
            this.nameLabel.setText((attachment == null ? "" : attachment.name));
            this.iconWidget.setDrawable(attachment == null ? null : EditorGlobals.getAttachmentIcon(attachment, false));
            this.attachmentModel = attachment;
        }
        super.act(delta);
    }

    public void setSlotModel(SlotModel slot) {
        this.slotModel = slot;
        this.attachmentModel = null;
        this.nameLabel.setText("");
        this.iconWidget.setDrawable((Drawable)null);
    }
}
