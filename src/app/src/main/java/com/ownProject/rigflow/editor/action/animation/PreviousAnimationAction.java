package com.ownProject.rigflow.editor.action.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;

public final class PreviousAnimationAction extends EditorAction {

    public PreviousAnimationAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        SkeletonModel skeleton = EditorGlobals.editor.getActiveSkeleton();
        if (skeleton == null) {
            return false;
        }
        AnimationModel animation = skeleton.getSelectedAnimation(true);
        if (animation == null) {
            animation = skeleton.animations.first();
        }
        Array<AnimationModel> previous = EditorGlobals.editor.animationBackHistory;
        Array<AnimationModel> history = EditorGlobals.editor.animationForwardHistory;
        if (history.isEmpty() || history.peek() != animation) {
            history.add(animation);
        }
        AnimationModel animationModel;
        if (previous.size != 0) {
            animationModel = previous.pop();
        } else {
            int prevIndex = animation.skeleton.animations.indexOf(animation, true) - 1;
            if (prevIndex < 0) {
                prevIndex = animation.skeleton.animations.size - 1;
            }
            animationModel = animation.skeleton.animations.get(prevIndex);
        }
        AnimationModel target = animationModel;
        if (target != target.skeleton.getSelectedAnimation(true)) {
            animationModel.setSelected(true);
            EditorGlobals.ui.refreshAfterAnimationChange(animationModel);
        }
        return true;
    }
}

