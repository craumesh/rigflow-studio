package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class CutAction extends EditorAction {

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.dopesheetFocused) {
            if (!EditorGlobals.ui.dopesheet.dopesheet.keyCutButton.isDisabled()) {
                EditorGlobals.ui.dopesheet.dopesheet.keyCutButton.toggle();
                return true;
            }
        }
        return false;
    }
}

