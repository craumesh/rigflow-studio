package com.ownProject.rigflow.editor.action.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;

public final class PreviousSkinAction extends EditorAction {

    public PreviousSkinAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        SkeletonModel activeSkeleton = EditorGlobals.editor.getActiveSkinSkeleton();
        if (activeSkeleton == null) {
            return false;
        }
        SkinModel skinModel = activeSkeleton.skin;
        if (skinModel == null) {
            skinModel = activeSkeleton.skins.first();
        }
        Array<SkinModel> backStack = EditorGlobals.editor.skinBackHistory;
        Array<SkinModel> forwardStack = EditorGlobals.editor.skinForwardHistory;
        if (forwardStack.isEmpty() || forwardStack.peek() != skinModel) {
            forwardStack.add(skinModel);
        }
        SkinModel previousSkin;
        if (backStack.size != 0) {
            previousSkin = backStack.pop();
        } else {
            int skinIndex = skinModel.skeleton.skins.indexOf(skinModel, true) - 1;
            if (skinIndex < 0) {
                skinIndex = skinModel.skeleton.skins.size - 1;
            }
            previousSkin = skinModel.skeleton.skins.get(skinIndex);
        }
        if (previousSkin != previousSkin.skeleton.skin) {
            previousSkin.skeleton.setSkinActive(previousSkin, true, true);
            EditorGlobals.ui.refreshAfterSkinChange(previousSkin);
        }
        return true;
    }
}

