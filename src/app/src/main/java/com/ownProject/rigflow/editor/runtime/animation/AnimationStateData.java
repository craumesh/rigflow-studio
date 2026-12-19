package com.ownProject.rigflow.editor.runtime.animation;

import com.ownProject.rigflow.editor.runtime.SkeletonData;

public final class AnimationStateData {
    final SkeletonData skeletonData;
    public float defaultMix;

    public AnimationStateData(SkeletonData skeletonData) {
        if (skeletonData == null) {
            throw new IllegalArgumentException("skeletonData cannot be null.");
        }
        this.skeletonData = skeletonData;
    }

    public float getMix(Animation from, Animation to) {
        if (from == null) {
            throw new IllegalArgumentException("from cannot be null.");
        }
        if (to == null) {
            throw new IllegalArgumentException("to cannot be null.");
        }
        return this.defaultMix;
    }
}

