package org.rigflow.editor.tool.mode;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.ClippingAttachmentModel;
import org.rigflow.editor.model.DrawOrderEntryModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.properties.attachment.ClippingEndSlotEditListener;
import org.rigflow.editor.undo.UndoManager;

public final class ClippingEndSlotPicker extends SelectClippingEndSlotMode {
    private ClippingEndSlotEditListener listener;

    public ClippingEndSlotPicker(ClippingEndSlotEditListener notifyListener) {
        this.listener = notifyListener;
    }

    @Override
    public boolean isValidTarget(Object item) {
        SlotModel slotModel;
        if (item instanceof AttachmentModel) {
            slotModel = ((AttachmentModel)item).slot;
        } else if (item instanceof SlotModel) {
            slotModel = (SlotModel)item;
        } else if (item instanceof DrawOrderEntryModel) {
            slotModel = ((DrawOrderEntryModel)item).slotModel;
        } else {
            return false;
        }
        return slotModel.skeleton == this.listener.panel.attachmentModel.getActiveSkeleton();
    }

    @Override
    public boolean applyTarget(Object item) {
        SlotModel slot = item instanceof AttachmentModel ? ((AttachmentModel)item).slot : (item instanceof DrawOrderEntryModel ? ((DrawOrderEntryModel)item).slotModel : (SlotModel)item);
        ClippingAttachmentModel clipping = (ClippingAttachmentModel)this.listener.panel.attachmentModel;
        UndoManager.beginAndRecord(clipping);
        clipping.endSlot = slot;
        this.listener.panel.endSlotLabel.setSlot(slot);
        EditorGlobals.actions.selectOnly(clipping);
        return true;
    }

    @Override
    public void onFinish() {
        this.listener.panel.endSlotEditButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Clipping") + ": " + EditorGlobals.localize("Choose End Slot");
    }
}

