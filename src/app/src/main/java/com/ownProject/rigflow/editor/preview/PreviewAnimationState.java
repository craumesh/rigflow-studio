package com.ownProject.rigflow.editor.preview;

import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.animation.AnimationState;
import com.ownProject.rigflow.editor.runtime.animation.AnimationStateData;

public final class PreviewAnimationState extends AnimationState {
    public PreviewAnimationState() {
        super(new AnimationStateData(new SkeletonData()));
        this.getData().defaultMix = 0.25f;
    }
}

