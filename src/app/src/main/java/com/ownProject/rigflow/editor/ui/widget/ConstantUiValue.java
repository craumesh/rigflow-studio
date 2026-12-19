package com.ownProject.rigflow.editor.ui.widget;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Value;

public final class ConstantUiValue extends Value {
    private float value;

    public ConstantUiValue(float value) {
        this.value = value;
    }

    @Override
    public float get(Actor actor) {
        return actor == null ? 0.0f : this.value;
    }
}

