package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.input.GestureDetector.GestureListener;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ViewportGestureDetector extends GestureDetector {

    public ViewportGestureDetector(float halfTapSquareSize, float tapCountInterval, float longPressDuration, float maxFlingDelay, GestureListener listener) {
        super(halfTapSquareSize, tapCountInterval, longPressDuration, maxFlingDelay, listener);
    }

    @Override
    public boolean touchUp(float x, float y, int pointer, int button) {
        WarpCanvasOverlay.endDrag();
        EditorGlobals.ui.topBar.viewportZoomPanel.onTouchUp();
        return super.touchUp(x, y, pointer, button);
    }
}

