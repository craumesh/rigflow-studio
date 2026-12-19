package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;

public final class MainViewportZoomPanel extends ViewportZoomPanel {

    public MainViewportZoomPanel(Actor actor, OrthographicCamera orthographicCamera) {
        super(actor, orthographicCamera, true);
    }

    @Override
    public float getHorizontalMargin() {
        return 12.0f;
    }

    @Override
    public float getBottomMargin() {
        return 12.0f;
    }

    @Override
    public Vector2 computeCenterOffset(float value) {
        if (value != 1.0f) {
            throw new UnsupportedOperationException();
        }
        return this.centerOffset.set(0.0f, 0.0f);
    }
}

