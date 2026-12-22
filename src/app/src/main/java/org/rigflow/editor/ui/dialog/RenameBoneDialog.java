package org.rigflow.editor.ui.dialog;

import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.RigNameLink;
import org.rigflow.editor.ui.widget.EditorCheckBox;
import org.rigflow.editor.undo.UndoManager;

public final class RenameBoneDialog extends NameInputDialog {
    private static boolean renameSlotChecked = true;
    private static boolean renameAttachmentChecked = true;
    private BoneModel boneModel;
    private SlotModel matchingSlot;
    private AttachmentModel attachmentModel;
    private CheckBox renameSlotCheckBox;
    private CheckBox renameAttachmentCheckBox;

    public RenameBoneDialog(BoneModel bone) {
        super(EditorGlobals.localize("Rename Bone"), EditorGlobals.localize("Enter a new name for the bone:"), bone);
        this.boneModel = bone;
        Table table = new Table();
        table.defaults().space(1.0f).left();
        slotSearch:
        for (SlotModel slotModel : bone.skeleton.slots) {
            if (slotModel.bone != bone || !slotModel.name.equals(bone.name)) continue;
            this.matchingSlot = slotModel;
            this.renameSlotCheckBox = new EditorCheckBox(EditorGlobals.localize("Rename slot"));
            table.add(this.renameSlotCheckBox);
            this.renameSlotCheckBox.setChecked(renameSlotChecked);
            table.row();
            for (AttachmentModel attachment : bone.skeleton.attachments) {
                if (attachment.slot != slotModel || attachment.skinPlaceholder != null || !attachment.name.equals(bone.name)) continue;
                this.attachmentModel = attachment;
                this.renameAttachmentCheckBox = new EditorCheckBox(EditorGlobals.localize("Rename attachment"));
                table.add(this.renameAttachmentCheckBox);
                this.renameAttachmentCheckBox.setChecked(renameAttachmentChecked);
                break slotSearch;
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
        if (!RenameBoneDialog.validateUniqueName(this, name, this.boneModel, EditorGlobals.localize("A bone with this name already exists.\nPlease enter a unique bone name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    protected void applyName(String newName) {
        String oldName = this.boneModel.name;
        this.boneModel.name = newName;
        RigNameLink.follow(this.boneModel, oldName);
        if (this.renameSlotCheckBox != null) {
            renameSlotChecked = this.renameSlotCheckBox.isChecked();
            if (this.renameSlotCheckBox.isChecked()) {
                UndoManager.record(this.matchingSlot);
                this.matchingSlot.name = newName;
                RigNameLink.follow(this.matchingSlot, oldName);
            }
        }
        if (this.renameAttachmentCheckBox != null) {
            renameAttachmentChecked = this.renameAttachmentCheckBox.isChecked();
            if (this.renameAttachmentCheckBox.isChecked()) {
                UndoManager.record(this.attachmentModel);
                this.attachmentModel.name = newName;
            }
        }
        EditorGlobals.tree.rebuildSkeletonTree(this.boneModel.skeleton, true, true);
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
    }
}

