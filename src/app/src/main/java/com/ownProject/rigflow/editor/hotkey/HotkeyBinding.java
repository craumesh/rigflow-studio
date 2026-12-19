package com.ownProject.rigflow.editor.hotkey;

import com.badlogic.gdx.utils.CharArray;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class HotkeyBinding {
    public String section;
    public int keyCode;
    public char keyChar;
    public boolean shift;
    public boolean ctrl;
    public boolean alt;
    public String keyName;
    public EditorAction editorAction;

    public boolean matchesKey(int pressedKeyCode, boolean shiftDown, boolean altDown, boolean ctrlDown) {
        if (this.keyCode == 0) {
            return false;
        }
        if (pressedKeyCode != this.keyCode) {
            return false;
        }
        if (this.shift && !shiftDown) {
            return false;
        }
        if (this.ctrl && !ctrlDown) {
            return false;
        }
        return !this.alt || altDown;
    }

    public String toDisplayString(boolean isMac) {
        CharArray builder = new CharArray();
        String part;
        CharArray appendTarget;
        if (this.ctrl) {
            part = isMac ? "Cmd+" : "Ctrl+";
            appendTarget = builder;
            appendTarget.append(part);
        }
        if (this.shift) {
            part = "Shift+";
            appendTarget = builder;
            appendTarget.append(part);
        }
        if (this.alt) {
            part = isMac ? "Opt+" : "Alt+";
            appendTarget = builder;
            appendTarget.append(part);
        }
        if (this.keyName != null) {
            part = EditorGlobals.advancedPrefs.keyboardType.toQwertyKey(this.keyName);
            appendTarget = builder;
            appendTarget.append(part);
        }
        return builder.toString();
    }

    public String toString() {
        CharArray builder = new CharArray();
        String part = this.editorAction.name;
        builder.append(part);
        part = ": ";
        builder.append(part);
        if (this.ctrl) {
            part = HotkeyManager.isMac ? "Cmd+" : "Ctrl+";
            builder.append(part);
        }
        if (this.shift) {
            part = "Shift+";
            builder.append(part);
        }
        if (this.alt) {
            part = HotkeyManager.isMac ? "Opt+" : "Alt+";
            builder.append(part);
        }
        if (this.keyName != null) {
            part = EditorGlobals.advancedPrefs.keyboardType.toQwertyKey(this.keyName);
            builder.append(part);
        }
        return builder.toString();
    }
}

