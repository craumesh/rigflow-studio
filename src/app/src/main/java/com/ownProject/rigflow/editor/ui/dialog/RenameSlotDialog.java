package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class RenameSlotDialog extends NameInputDialog {
    private static boolean isRenameAttachmentChecked = true;
    private SlotModel slotModel;
    private AttachmentModel attachmentModel;
    private CheckBox renameAttachmentCheckBox;

    public RenameSlotDialog(SlotModel slot) {
        super(EditorGlobals.localize("Rename Slot#startcaps"), EditorGlobals.localize("Enter a new name for the slot:"), slot);
        this.slotModel = slot;
        Table table = new Table();
        table.defaults().space(1.0f).left();
        for (AttachmentModel attachment : slot.skeleton.attachments) {
            if (attachment.slot == slot && attachment.skinPlaceholder == null && attachment.name.equals(slot.name)) {
                this.attachmentModel = attachment;
                this.renameAttachmentCheckBox = new EditorCheckBox(EditorGlobals.localize("Rename attachment"));
                table.add(this.renameAttachmentCheckBox);
                this.renameAttachmentCheckBox.setChecked(isRenameAttachmentChecked);
                break;
            }
        }
        if (table.hasChildren()) {
            this.getContentTable().row();
            this.getContentTable().add(table);
            this.getContentTable().padBottom(6.0f).padTop(2.0f);
        } else {
            this.getContentTable().padBottom(10.0f).padTop(2.0f);
        }
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String name = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, name)) {
            return;
        }
        if (!RenameSlotDialog.validateUniqueName(this, name, this.slotModel, EditorGlobals.localize("A slot with this name already exists.\nPlease enter a unique slot name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    protected void applyName(String name) {
        this.slotModel.name = name;
        if (this.renameAttachmentCheckBox != null) {
            isRenameAttachmentChecked = this.renameAttachmentCheckBox.isChecked();
            if (isRenameAttachmentChecked) {
                UndoManager.record(this.attachmentModel);
                this.attachmentModel.name = name;
            }
        }
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.tree.rebuildSkeletonTree(this.slotModel.skeleton, true, true);
        EditorGlobals.ui.updateToolbar();
    }
}

