package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.tool.BoneCreateTool;
import com.ownProject.rigflow.editor.ui.dialog.NewTransformConstraintNameDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class NewTransformConstraintMode extends BoneSelectMode {
    public final SkeletonModel skeletonModel;
    public final Array<BoneModel> bones;
    public BoneModel createdTargetBone;

    public NewTransformConstraintMode(Array<BoneModel> selectedBones) {
        this.bones = selectedBones;
        this.skeletonModel = selectedBones.first().skeleton;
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
        int count = this.bones.size;
        for (int j = 0; j < count; ++j) {
            if (!this.bones.get(j).isAncestorOf(boneModel)) continue;
            return false;
        }
        return true;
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
        new NewTransformConstraintNameDialog(this, EditorGlobals.localize("New Transform Constraint"), EditorGlobals.localize("Enter a name to create a new transform constraint:"), null, boneModel).show(EditorGlobals.stage);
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
        return EditorGlobals.localize("New Transform Constraint") + ": " + EditorGlobals.localize("Choose Target");
    }
}

