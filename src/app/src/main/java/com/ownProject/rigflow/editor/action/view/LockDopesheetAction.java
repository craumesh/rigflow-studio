package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class LockDopesheetAction extends EditorAction {

    public LockDopesheetAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.lockToggleButton.toggle();
        return true;
    }
}

