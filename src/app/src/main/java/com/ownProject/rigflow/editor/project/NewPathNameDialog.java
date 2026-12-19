package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.PathEditMode;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.dialog.NewAttachmentNameDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class NewPathNameDialog extends NewAttachmentNameDialog {
    private ProjectActions projectActions;

    NewPathNameDialog(ProjectActions actions, String title, String prompt, BoneModel bone, SlotModel slotModel, SkinPlaceholderModel placeholder) {
        super(title, prompt, bone, slotModel, placeholder);
        this.projectActions = actions;
        this.shouldBeginUndo = false;
    }

    @Override
    public void applyName(String name) {
        UndoManager.setUnlimitedHistory(false);
        UndoManager.setBatching(true);
        int undoMark = UndoManager.getLatestRecordId();
        PathAttachmentModel path = new PathAttachmentModel();
        path.name = name;
        path.resetWeights();
        if (this.targetSlot == null) {
            this.targetSlot = this.projectActions.createSlotModel(this, this.boneModel, name, path, false);
            if (this.targetSlot == null) {
                UndoManager.setUnlimitedHistory(true);
                UndoManager.setBatching(false);
                return;
            }
            UndoManager.unrecord(path);
        } else {
            path.slot = this.targetSlot;
            UndoManager.record(this.targetSlot.skeleton.attachments);
            this.targetSlot.skeleton.attachments.add(path);
            EditorGlobals.refreshItemName(path);
            path.slot.setCurrentAttachment(path, false);
        }
        path.updateAttachment();
        path.weights.addBone(this.boneModel, 1.0f, false);
        if (this.skinPlaceholderModel != null) {
            this.projectActions.treePanel.treeHierarchyHelper.dropItem(null, path, this.skinPlaceholderModel, false);
            this.projectActions.treePanel.treeHierarchyHelper.finishDrop();
            this.skinPlaceholderModel.slot.setCurrentAttachment(this.skinPlaceholderModel, true);
        }
        UndoManager.setBatching(false);
        SkeletonModel skeleton = this.targetSlot.skeleton;
        this.projectActions.treePanel.rebuildSkeletonTree(skeleton, true, true);
        this.projectActions.treePanel.selectItem(path, true);
        EditorGlobals.ui.updateToolbar();
        path.updateAttachment();
        this.projectActions.treePanel.propertyPanels.pathAttachmentPropertyPanel.setPathAttachment(path);
        ImageTextButton imageTextButton = this.projectActions.treePanel.propertyPanels.pathAttachmentPropertyPanel.editPathButton;
        if (imageTextButton.isChecked()) {
            imageTextButton.toggle();
        }
        imageTextButton.toggle();
        ((PathEditMode)EditorGlobals.editor.selectionMgr).undoMark = undoMark;
        PathEditMode.pathEditDialog.editPathNewButton.toggle();
    }
}

