package com.ownProject.rigflow.editor.tool.mode;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SelectIkConstraintBonesMode extends BoneSelectMode {
    private final IkConstraintModel ikConstraintModel;

    public SelectIkConstraintBonesMode(IkConstraintModel ikConstraint) {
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
        if (boneModel.parent != this.ikConstraintModel.bones.first()) {
            return false;
        }
        if (boneModel.transformMode != TransformMode.normal) {
            return false;
        }
        return this.ikConstraintModel.bones.size <= 1 || boneModel != this.ikConstraintModel.bones.get(1);
    }

    @Override
    public boolean applyTarget(Object target) {
        UndoManager.beginAndRecord(this.ikConstraintModel.bones);
        if (this.ikConstraintModel.bones.size == 1) {
            this.ikConstraintModel.bones.add((BoneModel)target);
        } else {
            this.ikConstraintModel.bones.set(1, (BoneModel)target);
        }
        EditorGlobals.tree.rebuildSkeletonTree(this.ikConstraintModel.skeleton);
        return true;
    }

    @Override
    public void onFinish() {
        EditorGlobals.tree.propertyPanels.singleBoneIkConstraintPanel.editChildButton.setChecked(false);
        EditorGlobals.tree.propertyPanels.twoBoneIkConstraintPanel.editChildButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("IK Constraint") + ": " + EditorGlobals.localize("Choose Child");
    }
}

