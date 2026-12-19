package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class LastToolAction extends EditorAction {

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.selectionMgr == EditorGlobals.actions) {
            return EditorGlobals.actions.switchToPreviousTool();
        }
        return false;
    }
}

