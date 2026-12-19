package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.constraint.NewIkConstraintNameDialog;
import com.ownProject.rigflow.editor.tool.BoneCreateTool;
import com.ownProject.rigflow.editor.tool.SelectionHitPriority;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class NewIkConstraintMode extends BoneSelectMode {
    public final SkeletonModel skeletonModel;
    public final BoneModel parentBone;
    public final BoneModel childBone;
    public BoneModel createdTargetBone;

    public NewIkConstraintMode(BoneModel parent, BoneModel child) {
        this.parentBone = parent;
        this.childBone = child;
        this.skeletonModel = parent.skeleton;
    }

    @Override
    public void updateHoverTarget(Vector2 position, float tolerance) {
        this.selectionBox.hoveredTarget = this.pickBone(position, tolerance, SelectionHitPriority.boneOrOtherNoSelection);
        if (this.selectionBox.hoveredTarget != null) {
            if (!this.isValidTarget(this.selectionBox.hoveredTarget)) {
                this.selectionBox.hoveredTarget = null;
            }
        }
        EditorGlobals.ui.topBar.updateStatusLabel();
    }

    @Override
    public boolean isValidTarget(Object candidate) {
        if (!(candidate instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)candidate;
        if (boneModel.skeleton != this.skeletonModel) {
            return false;
        }
        return !this.parentBone.isAncestorOf(boneModel);
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (super.tap(x, y, count, button)) {
            return true;
        }
        this.createdTargetBone = BoneCreateTool.createBone(this.skeletonModel.bones.first(), EditorGlobals.editor.screenToWorld(x, y), false);
        this.createdTargetBone.name = EditorGlobals.uniqueName("target", this.skeletonModel.bones, null);
        this.selectTarget(this.createdTargetBone);
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        if (this.createdTargetBone == null) {
            UndoManager.beginGroup();
        }
        BoneModel boneModel = (BoneModel)target;
        new NewIkConstraintNameDialog(this, EditorGlobals.localize("New IK Constraint"), EditorGlobals.localize("Enter a name to create a new IK constraint:"), null, boneModel).show(EditorGlobals.stage);
        return true;
    }

    @Override
    public void onCancel() {
        if (this.createdTargetBone != null) {
            this.skeletonModel.deleteBone(this.createdTargetBone, 0);
            UndoManager.commitGroup();
        }
    }

    @Override
    public void onFinish() {
        EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.cancelNewConstraint();
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("New IK Constraint") + ": " + EditorGlobals.localize("Choose Target");
    }
}

