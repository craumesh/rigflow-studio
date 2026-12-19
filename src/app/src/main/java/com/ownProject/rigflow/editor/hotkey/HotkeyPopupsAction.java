package com.ownProject.rigflow.editor.hotkey;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class HotkeyPopupsAction extends EditorAction {

    public HotkeyPopupsAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.hotkeyPopupMode = (EditorGlobals.ui.hotkeyPopupMode + 1) % 3;
        return true;
    }
}

