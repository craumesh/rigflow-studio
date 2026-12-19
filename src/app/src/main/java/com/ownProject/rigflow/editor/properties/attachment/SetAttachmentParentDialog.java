package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.slot.NewSlotNameFocusListener;
import com.ownProject.rigflow.editor.properties.slot.SlotNameSelectBox;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.ExistingSlotSelectTouchListener;

public final class SetAttachmentParentDialog extends EditorDialog {
    private BoneModel targetBone;
    private AttachmentModel attachmentModel;
    private SelectBox<SlotModel> existingSlotSelectBox;
    private CheckBox moveTheCurrentSlotRadio;
    public CheckBox addToExistingSlotRadio;
    public CheckBox createANewSlotRadio;
    public EditorTextField textField;
    private final Array<SlotModel> existingSlots;

    public SetAttachmentParentDialog(BoneModel boneModel, AttachmentModel attachment, Array<SlotModel> existingSlotList) {
        super(EditorGlobals.localize("Set Parent"));
        this.targetBone = boneModel;
        this.attachmentModel = attachment;
        this.existingSlots = existingSlotList;
        this.existingSlotSelectBox = new SlotNameSelectBox(false);
        this.existingSlotSelectBox.setItems(existingSlotList);
        this.textField = new EditorTextField(EditorGlobals.uniqueName(boneModel.name, boneModel.skeleton.slots, null));
        this.textField.setFocusTraversal(false);
        this.moveTheCurrentSlotRadio = new EditorCheckBox(EditorGlobals.localize("Move the current slot:"), "radio");
        this.moveTheCurrentSlotRadio.setChecked(true);
        this.addToExistingSlotRadio = new EditorCheckBox(EditorGlobals.localize("Add to an existing slot:"), "radio");
        this.createANewSlotRadio = new EditorCheckBox(EditorGlobals.localize("Create a new slot:"), "radio");
        new EditorButtonGroup(this.moveTheCurrentSlotRadio, this.addToExistingSlotRadio, this.createANewSlotRadio);
        Table optionsTable = new Table(EditorGlobals.skin);
        optionsTable.defaults().space(6.0f).left();
        optionsTable.row().height(EditorGlobals.buttonHeight).padBottom(1.0f);
        if (!attachment.slot.name.equals("__drag")) {
            optionsTable.add(this.moveTheCurrentSlotRadio);
            optionsTable.add(attachment.slot.name).expandX().padTop(-2.0f).row();
        }
        if (existingSlotList.notEmpty()) {
            optionsTable.add(EditorGlobals.rowTable(6, this.addToExistingSlotRadio, this.existingSlotSelectBox)).colspan(2).row();
        }
        optionsTable.add(EditorGlobals.rowTable(6, this.createANewSlotRadio, this.textField)).colspan(2);
        this.getContentTable().padTop(2.0f).padBottom(10.0f);
        this.getContentTable().defaults().left();
        this.text(EditorGlobals.localize("Choose how to move the attachment to the bone:")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().row();
        this.getContentTable().add(optionsTable);
        this.existingSlotSelectBox.addListener(new ExistingSlotSelectTouchListener(this));
        this.textField.addListener(new NewSlotNameFocusListener(this));
    }

    @Override
    public void onResult(Object slot) {
        if (!((Boolean)slot)) {
            return;
        }
        UndoManager.beginGroup();
        if (this.moveTheCurrentSlotRadio.isChecked()) {
            SlotModel attachmentSlot = this.attachmentModel.slot;
            EditorGlobals.tree.treeHierarchyHelper.dropItem(null, attachmentSlot, this.targetBone, false);
            EditorGlobals.tree.treeHierarchyHelper.finishDrop();
            return;
        }
        SlotModel slotModel;
        if (this.createANewSlotRadio.isChecked()) {
            String slotName = this.textField.getText().trim();
            if (!this.validateNameNotEmpty(this, slotName)) {
                return;
            }
            slotModel = new SlotModel();
            slotModel.skeleton = this.targetBone.skeleton;
            slotModel.bone = this.targetBone;
            slotModel.name = slotName;
            if (!SetAttachmentParentDialog.validateUniqueName(this, slotName, slotModel, EditorGlobals.localize("A slot with this name already exists.\nPlease enter a unique slot name."))) {
                return;
            }
            slotModel.syncRuntimeSlot();
            UndoManager.record(this.targetBone.skeleton.slots);
            UndoManager.record(this.targetBone.skeleton.drawOrder);
            int insertIndex = this.targetBone.skeleton.slots.indexOf(this.attachmentModel.slot, true);
            if (insertIndex == -1) {
                insertIndex = this.targetBone.skeleton.slots.size;
            }
            this.targetBone.skeleton.slots.insert(insertIndex, slotModel);
            this.targetBone.skeleton.drawOrder.insert(insertIndex, slotModel);
        } else {
            slotModel = this.existingSlots.get(this.existingSlotSelectBox.getSelectedIndex());
        }
        SkeletonModel skeletonModel = this.attachmentModel.getActiveSkeleton();
        EditorGlobals.tree.rebuildSkeletonTree(skeletonModel, true, true);
        EditorGlobals.tree.treeHierarchyHelper.dropItem(null, this.attachmentModel, slotModel, false);
        EditorGlobals.tree.treeHierarchyHelper.finishDrop();
    }
}

