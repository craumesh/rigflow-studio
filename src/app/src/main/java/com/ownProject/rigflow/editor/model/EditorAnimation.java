package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.animation.Animation;

public final class EditorAnimation extends Animation {
    public final AnimationModel animationModel;

    public EditorAnimation(AnimationModel animation) {
        super("", new Array<>(0), 0.0f);
        this.animationModel = animation;
    }
}

