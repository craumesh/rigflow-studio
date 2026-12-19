package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BindBonesMode extends BoneSelectMode {
    private Array<SkinModel> skins;
    private Table table;
    private ImageTextButton actionButton;

    public BindBonesMode(Array<SkinModel> skins, Table ownerTable, ImageTextButton button) {
        this.skins = skins;
        this.table = ownerTable;
        this.actionButton = button;
    }

    @Override
    public boolean isValidTarget(Object candidate) {
        if (candidate instanceof BoneModel) {
            BoneModel boneModel = (BoneModel)candidate;
            if (boneModel.parent == null) {
                return false;
            }
            for (SkinModel skinModel : this.skins) {
                if (boneModel.skeleton != skinModel.skeleton) {
                    return false;
                }
                if (skinModel.bones.contains(boneModel, true)) continue;
                return true;
            }
        } else if (candidate instanceof ConstraintModel) {
            ConstraintModel constraintModel = (ConstraintModel)candidate;
            for (SkinModel constraintSkin : this.skins) {
                if (constraintModel.skeleton != constraintSkin.skeleton) {
                    return false;
                }
                if (constraintSkin.constraints.contains(constraintModel, true)) continue;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean applyTarget(Object selected) {
        UndoManager.beginGroup();
        if (selected instanceof BoneModel) {
            BoneModel bone = (BoneModel)selected;
            for (SkinModel skinModel : this.skins) {
                skinModel.addBone(bone);
            }
            UndoManager.beginGroup();
            SkinMembershipService.propagateBoneToSkins(bone, this.skins);
        } else {
            ConstraintModel constraintModel = (ConstraintModel)selected;
            for (SkinModel constraintSkin : this.skins) {
                constraintSkin.addConstraint(constraintModel);
            }
        }
        SkinMembershipService.commitAndRebuildTrees(this.skins);
        return false;
    }

    @Override
    public void onFinish() {
        if (this.table != null) {
            EditorGlobals.finishActions(this.table);
        }
        this.actionButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return (this.skins.size == 1 ? EditorGlobals.localize("Skin") : EditorGlobals.localize("Skins")) + ": " + EditorGlobals.localize("Choose Bones/Constraints");
    }
}

