package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class AutoKeyAction extends EditorAction {

    public AutoKeyAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.autoKeyButton.toggle();
        return true;
    }
}

