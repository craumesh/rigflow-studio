package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.InputAdapter;
import com.ownProject.rigflow.editor.Editor;

public final class DuplicateMouseEventFilter extends InputAdapter {
    private int lastMoveX = 0x7FFFFFFE;
    private int lastMoveY = 0x7FFFFFFE;
    private int lastDragX = 0x7FFFFFFE;
    private int lastDragY = 0x7FFFFFFE;
    private Editor editor;

    public DuplicateMouseEventFilter(Editor editor) {
        this.editor = editor;
    }

    @Override
    public boolean keyUp(int keycode) {
        if (this.editor.modeKeysDown.remove(keycode)) {
            this.editor.selectionMgr.keyUp(keycode);
        }
        return false;
    }

    @Override
    public boolean mouseMoved(int screenX, int screenY) {
        if (this.lastMoveX == screenX && this.lastMoveY == screenY) {
            return true;
        }
        this.lastMoveX = screenX;
        this.lastMoveY = screenY;
        return false;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
        if (this.lastDragX == screenX && this.lastDragY == screenY) {
            return true;
        }
        this.lastDragX = screenX;
        this.lastDragY = screenY;
        return false;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        this.lastDragX = 0x7FFFFFFE;
        this.lastDragY = 0x7FFFFFFE;
        this.lastMoveX = 0x7FFFFFFE;
        this.lastMoveY = 0x7FFFFFFE;
        return false;
    }
}

