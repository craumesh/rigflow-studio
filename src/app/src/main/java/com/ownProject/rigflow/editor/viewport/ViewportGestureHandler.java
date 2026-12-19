package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.input.GestureDetector.GestureAdapter;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ViewportGestureHandler extends GestureAdapter {
    private Editor editor;

    public ViewportGestureHandler(Editor editor) {
        this.editor = editor;
    }

    @Override
    public boolean touchDown(float x, float y, int pointer, int button) {
        EditorGlobals.ui.topBar.viewportZoomPanel.onTouchDown(button, true);
        if (!this.isPanButton(button) && EditorGlobals.isLeftButton(button) && WarpCanvasOverlay.activeDeformer() != null) {
            var cam = EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera;
            var world = cam.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(x, y, 0.0f)));
            if (WarpCanvasOverlay.beginDrag(world.x, world.y, 12.0f * cam.zoom)) {
                this.editor.viewportFocused = true;
                this.editor.dopesheetFocused = false;
                this.editor.treeFocused = false;
                return true;
            }
        }
        if (!this.isPanButton(button)) {
            this.editor.touchedModesByButton.put(button, this.editor.selectionMgr);
            this.editor.selectionMgr.touchDown(x, y, pointer, button);
        }
        this.editor.viewportFocused = true;
        this.editor.dopesheetFocused = false;
        this.editor.treeFocused = false;
        return false;
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (!EditorGlobals.ui.topBar.viewportZoomPanel.isPanning && !EditorGlobals.ui.topBar.viewportZoomPanel.isGesturePanning) {
            this.editor.selectionMgr.tap(x, y, count, button);
        }
        return false;
    }

    @Override
    public boolean pan(float x, float y, float deltaX, float deltaY) {
        if (WarpCanvasOverlay.isDragging()) {
            var cam = EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera;
            var world = cam.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(x, y, 0.0f)));
            WarpCanvasOverlay.updateDrag(world.x, world.y);
            return true;
        }
        if (EditorGlobals.isRightButtonPressed() || EditorGlobals.advancedPrefs.mouseMiddlePans && EditorGlobals.isMiddleButtonPressed() || EditorGlobals.ui.topBar.viewportZoomPanel.isPanning) {
            EditorGlobals.ui.topBar.viewportZoomPanel.onPan(x, y, deltaX, deltaY);
            return true;
        }
        return false;
    }

    @Override
    public boolean fling(float velocityX, float velocityY, int button) {
        if (this.isPanButton(button)) {
            return EditorGlobals.ui.topBar.viewportZoomPanel.onFling(velocityX, velocityY);
        }
        return false;
    }

    @Override
    public boolean zoom(float initialDistance, float distance) {
        EditorGlobals.ui.topBar.viewportZoomPanel.onZoomPinch(initialDistance, distance);
        return false;
    }

    private boolean isPanButton(int button) {
        if (EditorGlobals.ui.topBar.viewportZoomPanel.isGesturePanning) {
            return true;
        }
        if (EditorGlobals.isRightButton(button)) {
            return true;
        }
        return EditorGlobals.advancedPrefs.mouseMiddlePans && EditorGlobals.isMiddleButton(button);
    }
}

