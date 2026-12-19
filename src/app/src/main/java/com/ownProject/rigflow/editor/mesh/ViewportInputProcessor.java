package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.InputAdapter;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.SelectionManager;

public final class ViewportInputProcessor extends InputAdapter {
    private Editor editor;

    public ViewportInputProcessor(Editor editor) {
        this.editor = editor;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (!EditorGlobals.isRightButton(button)) {
            SelectionManager selectionManager = this.editor.touchedModesByButton.remove(button);
            if (selectionManager != null) {
                selectionManager.touchUp(screenX, screenY, pointer, button);
            }
        }
        return false;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
        if (this.editor.touchedModesByButton.size == 0) {
            return false;
        }
        SelectionManager activeManager = this.editor.touchedModesByButton.get(0);
        if (activeManager == null) {
            activeManager = this.editor.touchedModesByButton.get(1);
        }
        if (activeManager == null) {
            activeManager = this.editor.touchedModesByButton.get(2);
        }
        if (activeManager == null) {
            activeManager = this.editor.touchedModesByButton.values().next();
        }
        if (activeManager.activeButton != -1) {
            activeManager.selectionBox.touchDragged(screenX, screenY);
        }
        return false;
    }

    @Override
    public boolean mouseMoved(int screenX, int screenY) {
        if (this.editor.isExporting) {
            return true;
        }
        if (!EditorGlobals.ui.topBar.viewportZoomPanel.isPanning && !EditorGlobals.ui.topBar.viewportZoomPanel.isGesturePanning) {
            this.editor.selectionMgr.updateHoverAt(screenX, screenY);
        }
        return false;
    }

    @Override
    public boolean keyDown(int keycode) {
        this.editor.modeKeysDown.add(keycode);
        return this.editor.selectionMgr.keyDown(keycode);
    }

    @Override
    public boolean keyUp(int keycode) {
        return false;
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        int index = (int)amountY;
        return EditorGlobals.ui.topBar.viewportZoomPanel.onScrolled(index);
    }
}

