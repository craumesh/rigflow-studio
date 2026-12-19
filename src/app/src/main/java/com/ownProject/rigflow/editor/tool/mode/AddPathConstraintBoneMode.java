package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.properties.constraint.PathConstraintPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class AddPathConstraintBoneMode extends BoneSelectMode {
    private final PathConstraintModel pathConstraintModel;
    private final Array<BoneModel> originalBones;

    public AddPathConstraintBoneMode(PathConstraintModel pathConstraint) {
        this.pathConstraintModel = pathConstraint;
        this.originalBones = new Array<>(pathConstraint.bones);
    }

    @Override
    public void activate() {
        super.activate();
        UndoManager.record(this.pathConstraintModel.bones);
        this.pathConstraintModel.bones.clear();
    }

    @Override
    public boolean isValidTarget(Object candidate) {
        if (!(candidate instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)candidate;
        if (boneModel.skeleton != this.pathConstraintModel.skeleton) {
            return false;
        }
        if (boneModel.isAncestorOf(this.pathConstraintModel.getTargetBone())) {
            return false;
        }
        return !this.pathConstraintModel.bones.contains(boneModel, true);
    }

    @Override
    public boolean applyTarget(Object bone) {
        UndoManager.beginAndRecord(this.pathConstraintModel.bones);
        this.pathConstraintModel.bones.add((BoneModel)bone);
        EditorGlobals.tree.rebuildSkeletonTree(this.pathConstraintModel.skeleton);
        return false;
    }

    @Override
    public void onFinish() {
        ((Button)((PathConstraintPropertyPanel)EditorGlobals.tree.propertyPanels.pathConstraintEditPanel).editBonesButton).setChecked(false);
        if (this.pathConstraintModel.bones.isEmpty()) {
            this.pathConstraintModel.bones.addAll(this.originalBones);
        }
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Path Constraint") + ": " + EditorGlobals.localize("Choose Bones");
    }
}

