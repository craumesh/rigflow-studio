package com.ownProject.rigflow.editor.action.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;

public final class NextSkinAction extends EditorAction {

    public NextSkinAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        SkeletonModel skeleton = EditorGlobals.editor.getActiveSkinSkeleton();
        if (skeleton == null) {
            return false;
        }
        SkinModel skinModel = skeleton.skin;
        if (skinModel == null) {
            skinModel = skeleton.skins.peek();
        }
        Array<SkinModel> backStack = EditorGlobals.editor.skinBackHistory;
        Array<SkinModel> forwardStack = EditorGlobals.editor.skinForwardHistory;
        if (backStack.isEmpty() || backStack.peek() != skinModel) {
            backStack.add(skinModel);
        }
        SkinModel nextSkin;
        if (forwardStack.size != 0) {
            nextSkin = forwardStack.pop();
        } else {
            int nextIndex = skinModel.skeleton.skins.indexOf(skinModel, true) + 1;
            if (nextIndex == skinModel.skeleton.skins.size) {
                nextIndex = 0;
            }
            nextSkin = skinModel.skeleton.skins.get(nextIndex);
        }
        if (nextSkin != nextSkin.skeleton.skin) {
            nextSkin.skeleton.setSkinActive(nextSkin, true, true);
            EditorGlobals.ui.refreshAfterSkinChange(nextSkin);
        }
        return true;
    }
}

