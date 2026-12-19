package org.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.TransformConstraintModel;
import org.rigflow.editor.properties.constraint.TransformConstraintPropertyPanel;
import org.rigflow.editor.undo.UndoManager;

public final class SetTransformTargetBoneMode extends BoneSelectMode {
    private final TransformConstraintModel constraint;

    public SetTransformTargetBoneMode(TransformConstraintModel transformConstraintModel) {
        this.constraint = transformConstraintModel;
    }

    @Override
    public boolean isValidTarget(Object target) {
        if (!(target instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)target;
        if (boneModel.skeleton != this.constraint.skeleton) {
            return false;
        }
        int count = this.constraint.bones.size;
        for (int j = 0; j < count; ++j) {
            if (!this.constraint.bones.get(j).isAncestorOf(boneModel)) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        UndoManager.beginAndRecord(this.constraint);
        this.constraint.targetBone = (BoneModel)target;
        EditorGlobals.tree.rebuildSkeletonTree(this.constraint.skeleton);
        return true;
    }

    @Override
    public void onFinish() {
        ((Button)((TransformConstraintPropertyPanel)EditorGlobals.tree.propertyPanels.transformConstraintEditPanel).editTargetButton).setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Transform Constraint") + ": " + EditorGlobals.localize("Choose Target");
    }
}

