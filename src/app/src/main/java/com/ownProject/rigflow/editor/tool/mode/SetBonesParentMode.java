package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class SetBonesParentMode extends BoneSelectMode {
    private Array<BoneModel> bones;
    private Table toastTable;
    private ImageTextButton actionButton;

    SetBonesParentMode(Array<BoneModel> boneList, Table table, ImageTextButton setParentButton) {
        this.bones = boneList;
        this.toastTable = table;
        this.actionButton = setParentButton;
    }

    @Override
    public boolean isValidTarget(Object target) {
        if (!(target instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)target;
        for (BoneModel bone : this.bones) {
            if (boneModel == bone) {
                return false;
            }
            if (boneModel != bone.parent) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        UndoManager.beginGroup();
        UndoManager.setBatching(true);
        BoneModel boneModel = (BoneModel)target;
        for (BoneModel bone : this.bones) {
            EditorGlobals.tree.treeHierarchyHelper.dropItem(null, bone, boneModel, this.bones.size > 1);
        }
        UndoManager.setBatching(false);
        EditorGlobals.tree.treeHierarchyHelper.finishDrop();
        return true;
    }

    @Override
    public void onFinish() {
        if (this.toastTable != null) {
            EditorGlobals.finishActions(this.toastTable);
        }
        this.actionButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Bones") + ": " + EditorGlobals.localize("Set Parent");
    }
}

