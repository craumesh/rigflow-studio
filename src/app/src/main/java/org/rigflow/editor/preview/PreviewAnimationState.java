package org.rigflow.editor.preview;

import org.rigflow.editor.runtime.SkeletonData;
import org.rigflow.editor.runtime.animation.AnimationState;
import org.rigflow.editor.runtime.animation.AnimationStateData;

public final class PreviewAnimationState extends AnimationState {
    public PreviewAnimationState() {
        super(new AnimationStateData(new SkeletonData()));
        this.getData().defaultMix = 0.25f;
    }
}

