package com.ownProject.rigflow.editor.properties.constraint;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.tool.mode.NewIkConstraintMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class NewIkConstraintNameDialog extends NameInputDialog {
    private BoneModel targetBone;
    private NewIkConstraintMode constraintMode;

    public NewIkConstraintNameDialog(NewIkConstraintMode constraintMode, String title, String message, NamedItem namedItem, BoneModel bone) {
        super(title, message, namedItem);
        this.constraintMode = constraintMode;
        this.targetBone = bone;
        this.shouldBeginUndo = false;
        this.textField.setText(this.targetBone.name);
        this.textField.selectAll();
    }

    @Override
    public void onResult(Object result) {
        EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.cancelNewConstraint();
        if (!((Boolean)result)) {
            if (this.constraintMode.createdTargetBone != null) {
                this.constraintMode.skeletonModel.deleteBone(this.constraintMode.createdTargetBone, 0);
                UndoManager.commitGroup();
            }
            return;
        }
        String name = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, name)) {
            return;
        }
        if (!NewIkConstraintNameDialog.validateUniqueNameIn(this, name, null, this.constraintMode.skeletonModel.ikConstraints, EditorGlobals.localize("An IK constraint with this name already exists.\nPlease enter a unique IK constraint name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        UndoManager.record(this.constraintMode.skeletonModel.ikConstraints);
        IkConstraintModel constraint = new IkConstraintModel();
        constraint.skeleton = this.constraintMode.skeletonModel;
        constraint.name = name;
        constraint.bones.add(this.constraintMode.parentBone);
        if (this.constraintMode.childBone != null) {
            constraint.bones.add(this.constraintMode.childBone);
            constraint.setupBendDirection = this.constraintMode.childBone.getActiveRotation() < 0.0f ? -1 : 1;
        }
        constraint.targetBone = this.targetBone;
        this.constraintMode.skeletonModel.ikConstraints.add(constraint);
        this.constraintMode.skeletonModel.insertConstraint(constraint);
        if (constraint.targetBone.iconName.equals("bone")) {
            constraint.targetBone.iconName = "ik";
        }
        if (constraint.targetBone.color.equals(BoneModel.defaultColor)) {
            UndoManager.record(constraint.targetBone.color);
            constraint.targetBone.color.set(IkConstraintModel.defaultColor);
        }
        if (this.constraintMode.createdTargetBone != null) {
            this.constraintMode.createdTargetBone.name = EditorGlobals.uniqueName(name, this.constraintMode.skeletonModel.bones, null);
        }
        this.constraintMode.skeletonModel.updateWorldTransform();
        SkeletonModel skel = this.constraintMode.skeletonModel;
        EditorGlobals.tree.rebuildSkeletonTree(skel, true, true);
        ItemTreeNode node = EditorGlobals.selectionHistory.findNode(constraint);
        if (node != null) {
            node.expandTo();
            ItemTreeNode value = node;
            EditorGlobals.tree.selectNode(value, true);
        }
        EditorGlobals.ui.updateToolbar();
    }
}

