package com.ownProject.rigflow.editor.viewport;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SlotModel;

public final class SlotLabelWidget extends ViewportItemLabelWidget {
    SlotIconDrawable iconDrawable;

    public SlotLabelWidget() {
        this(new SlotIconDrawable(null));
    }

    private SlotLabelWidget(SlotIconDrawable iconDrawable) {
        super(EditorGlobals.skin, iconDrawable, "slotlabel");
        this.iconDrawable = iconDrawable;
    }

    @Override
    protected void onHoverEnter() {
        if (this.iconDrawable.slotModel != null) {
            this.highlightAndSetHover(
                this.iconDrawable.slotModel.getCurrentAttachment(),
                "over",
                this.iconDrawable.slotModel,
                this.iconDrawable.slotModel.drawOrderPart
            );
        } else {
            EditorGlobals.actions.labelHoverTarget = null;
        }
    }

    public void setSlot(SlotModel slot) {
        this.iconDrawable.slotModel = slot;
        this.nameLabel.setText((slot == null ? "" : slot.name));
    }
}
