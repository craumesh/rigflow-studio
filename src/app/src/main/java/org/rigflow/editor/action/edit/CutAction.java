package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

