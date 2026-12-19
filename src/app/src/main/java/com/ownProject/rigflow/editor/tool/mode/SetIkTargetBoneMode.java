package com.ownProject.rigflow.editor.tool.mode;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SetIkTargetBoneMode extends BoneSelectMode {
    private final IkConstraintModel ikConstraintModel;

    public SetIkTargetBoneMode(IkConstraintModel ikConstraint) {
        this.ikConstraintModel = ikConstraint;
    }

    @Override
    public boolean isValidTarget(Object target) {
        if (!(target instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)target;
        if (boneModel.skeleton != this.ikConstraintModel.skeleton) {
            return false;
        }
        if (boneModel == this.ikConstraintModel.bones.first()) {
            return false;
        }
        return !boneModel.isAncestorOf(this.ikConstraintModel.targetBone);
    }

    @Override
    public boolean applyTarget(Object target) {
        UndoManager.beginAndRecord(this.ikConstraintModel.bones);
        this.ikConstraintModel.bones.clear();
        this.ikConstraintModel.bones.add((BoneModel)target);
        EditorGlobals.tree.rebuildSkeletonTree(this.ikConstraintModel.skeleton);
        return true;
    }

    @Override
    public void onFinish() {
        EditorGlobals.tree.propertyPanels.singleBoneIkConstraintPanel.editButton.setChecked(false);
        EditorGlobals.tree.propertyPanels.twoBoneIkConstraintPanel.editButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("IK Constraint") + ": " + EditorGlobals.localize("Choose Parent");
    }
}

