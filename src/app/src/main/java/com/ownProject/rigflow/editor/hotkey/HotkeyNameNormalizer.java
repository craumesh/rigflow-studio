package com.ownProject.rigflow.editor.hotkey;

import com.badlogic.gdx.InputAdapter;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class HotkeyNameNormalizer extends InputAdapter {
    private final boolean skipWhenKeyboardFocused;
    private Editor editor;

    public HotkeyNameNormalizer(Editor editor, boolean skipWhenKeyboardFocused) {
        this.editor = editor;
        this.skipWhenKeyboardFocused = skipWhenKeyboardFocused;
    }

    @Override
    public boolean keyTyped(char ch) {
        if (this.editor.pressedHotkey != null) {
            return true;
        }
        if (ch == '\u0000') {
            return false;
        }
        if (this.skipWhenKeyboardFocused) {
            if (EditorGlobals.stage.getKeyboardFocus() != null) {
                return false;
            }
        }
        return this.editor.hotkeyManager.handleKeyTyped(Character.toUpperCase(ch));
    }

    @Override
    public boolean keyDown(int keycode) {
        if (this.editor.pressedHotkey != null) {
            this.editor.pressedHotkey.editorAction.release();
            this.editor.pressedHotkey = null;
        }
        if (this.skipWhenKeyboardFocused) {
            if (EditorGlobals.stage.getKeyboardFocus() != null) {
                return false;
            }
        }
        this.editor.pressedHotkey = this.editor.hotkeyManager.handleKeyDown(keycode);
        return this.editor.pressedHotkey != null;
    }

    @Override
    public boolean keyUp(int keycode) {
        if (this.editor.pressedHotkey != null) {
            this.editor.pressedHotkey.editorAction.release();
            this.editor.pressedHotkey = null;
        }
        return false;
    }
}

