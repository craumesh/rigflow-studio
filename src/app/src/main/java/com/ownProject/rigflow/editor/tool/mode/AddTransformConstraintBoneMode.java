package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.properties.constraint.TransformConstraintPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class AddTransformConstraintBoneMode extends BoneSelectMode {
    private final TransformConstraintModel transformConstraintModel;
    private final Array<BoneModel> originalBones;

    public AddTransformConstraintBoneMode(TransformConstraintModel transformConstraint) {
        this.transformConstraintModel = transformConstraint;
        this.originalBones = new Array<>(transformConstraint.bones);
    }

    @Override
    public void activate() {
        super.activate();
        UndoManager.record(this.transformConstraintModel.bones);
        this.transformConstraintModel.bones.clear();
    }

    @Override
    public boolean isValidTarget(Object candidate) {
        if (!(candidate instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)candidate;
        if (boneModel.skeleton != this.transformConstraintModel.skeleton) {
            return false;
        }
        if (boneModel.isAncestorOf(this.transformConstraintModel.targetBone)) {
            return false;
        }
        return !this.transformConstraintModel.bones.contains(boneModel, true);
    }

    @Override
    public boolean applyTarget(Object bone) {
        UndoManager.beginAndRecord(this.transformConstraintModel.bones);
        this.transformConstraintModel.bones.add((BoneModel)bone);
        EditorGlobals.tree.rebuildSkeletonTree(this.transformConstraintModel.skeleton);
        return false;
    }

    @Override
    public void onFinish() {
        ((Button)((TransformConstraintPropertyPanel)EditorGlobals.tree.propertyPanels.transformConstraintEditPanel).editButton).setChecked(false);
        if (this.transformConstraintModel.bones.isEmpty()) {
            this.transformConstraintModel.bones.addAll(this.originalBones);
        }
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Transform Constraint") + ": " + EditorGlobals.localize("Choose Bones");
    }
}

