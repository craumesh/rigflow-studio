package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class FirstKeyAction extends EditorAction {

    public FirstKeyAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.keyFirstButton.toggle();
        return true;
    }
}

