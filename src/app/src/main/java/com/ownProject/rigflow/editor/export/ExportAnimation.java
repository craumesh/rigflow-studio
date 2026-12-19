package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.model.ModelField;

public abstract class ExportAnimation extends ExportMultiOutput {
    @ModelField(id=5301, group="settings")
    public int animationRepeat = 1;
    @ModelField(id=5302, group="settings")
    public float animationPause;

    public ExportAnimation(String name) {
        super(name);
    }

    @Override
    public final int getAnimationRepeat() {
        return this.animationRepeat;
    }

    @Override
    public final float getAnimationPause() {
        return this.animationPause;
    }
}

