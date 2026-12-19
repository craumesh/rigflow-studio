package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class KeyShiftAction extends EditorAction {

    public KeyShiftAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.shiftButton.toggle();
        return true;
    }
}

