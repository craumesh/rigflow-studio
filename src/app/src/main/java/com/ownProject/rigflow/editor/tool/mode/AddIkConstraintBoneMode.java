package com.ownProject.rigflow.editor.tool.mode;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class AddIkConstraintBoneMode extends BoneSelectMode {
    private IkConstraintModel ikConstraintModel;

    public AddIkConstraintBoneMode(IkConstraintModel ikConstraint) {
        this.ikConstraintModel = ikConstraint;
    }

    @Override
    public boolean isValidTarget(Object candidate) {
        if (!(candidate instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)candidate;
        if (boneModel.skeleton != this.ikConstraintModel.skeleton) {
            return false;
        }
        if (boneModel == this.ikConstraintModel.targetBone) {
            return false;
        }
        int boneCount = this.ikConstraintModel.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            if (!this.ikConstraintModel.bones.get(j).isAncestorOf(boneModel)) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object bone) {
        UndoManager.beginAndRecord(this.ikConstraintModel);
        this.ikConstraintModel.targetBone = (BoneModel)bone;
        EditorGlobals.tree.rebuildSkeletonTree(this.ikConstraintModel.skeleton);
        return true;
    }

    @Override
    public void onFinish() {
        EditorGlobals.tree.propertyPanels.singleBoneIkConstraintPanel.editTargetButton.setChecked(false);
        EditorGlobals.tree.propertyPanels.twoBoneIkConstraintPanel.editTargetButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("IK Constraint") + ": " + EditorGlobals.localize("Choose Target");
    }
}

