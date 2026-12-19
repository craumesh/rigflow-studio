package com.ownProject.rigflow.editor.ui.dialog;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.tool.mode.NewTransformConstraintMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class NewTransformConstraintNameDialog extends NameInputDialog {
    private BoneModel targetBone;
    private NewTransformConstraintMode constraintMode;

    public NewTransformConstraintNameDialog(NewTransformConstraintMode constraintMode, String title, String message, NamedItem namedItem, BoneModel bone) {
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
        if (!NewTransformConstraintNameDialog.validateUniqueNameIn(this, name, null, this.constraintMode.skeletonModel.transformConstraints, EditorGlobals.localize("A transform constraint with this name already exists.\nPlease enter a unique transform constraint name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        UndoManager.record(this.constraintMode.skeletonModel.transformConstraints);
        TransformConstraintModel constraint = new TransformConstraintModel();
        constraint.skeleton = this.constraintMode.skeletonModel;
        constraint.name = name;
        constraint.bones = this.constraintMode.bones;
        constraint.targetBone = this.targetBone;
        // A new constraint follows its target fully, as new IK and path constraints do (and as the format's default
        // of 1 for a missing mix says); the model's fields start at 0.
        constraint.setupRotateMix = constraint.animateRotateMix = 1.0f;
        constraint.setupTranslateMix = constraint.animateTranslateMix = 1.0f;
        constraint.setupScaleMix = constraint.animateScaleMix = 1.0f;
        constraint.setupShearMix = constraint.animateShearMix = 1.0f;
        this.constraintMode.skeletonModel.transformConstraints.add(constraint);
        this.constraintMode.skeletonModel.insertConstraint(constraint);
        if (constraint.targetBone.color.equals(BoneModel.defaultColor)) {
            UndoManager.record(constraint.targetBone.color);
            constraint.targetBone.color.set(TransformConstraintModel.defaultColor);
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

