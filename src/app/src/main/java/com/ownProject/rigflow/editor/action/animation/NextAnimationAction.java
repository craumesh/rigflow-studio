package com.ownProject.rigflow.editor.action.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;

public final class NextAnimationAction extends EditorAction {

    public NextAnimationAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        SkeletonModel skeleton = EditorGlobals.editor.getActiveSkeleton();
        if (skeleton == null) {
            return false;
        }
        AnimationModel animation = skeleton.getSelectedAnimation(true);
        if (animation == null) {
            animation = skeleton.animations.peek();
        }
        Array<AnimationModel> next = EditorGlobals.editor.animationBackHistory;
        Array<AnimationModel> forwardStack = EditorGlobals.editor.animationForwardHistory;
        if (next.isEmpty() || next.peek() != animation) {
            next.add(animation);
        }
        AnimationModel animationModel;
        if (forwardStack.size != 0) {
            animationModel = forwardStack.pop();
        } else {
            int nextIndex = animation.skeleton.animations.indexOf(animation, true) + 1;
            if (nextIndex == animation.skeleton.animations.size) {
                nextIndex = 0;
            }
            animationModel = animation.skeleton.animations.get(nextIndex);
        }
        AnimationModel nextAnimation = animationModel;
        if (nextAnimation != nextAnimation.skeleton.getSelectedAnimation(true)) {
            animationModel.setSelected(true);
            EditorGlobals.ui.refreshAfterAnimationChange(animationModel);
        }
        return true;
    }
}

