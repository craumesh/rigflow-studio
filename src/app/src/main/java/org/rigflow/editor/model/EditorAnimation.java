package org.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.runtime.animation.Animation;

public final class EditorAnimation extends Animation {
    public final AnimationModel animationModel;

    public EditorAnimation(AnimationModel animation) {
        super("", new Array<>(0), 0.0f);
        this.animationModel = animation;
    }
}

