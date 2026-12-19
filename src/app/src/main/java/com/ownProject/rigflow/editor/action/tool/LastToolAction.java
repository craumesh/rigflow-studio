package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class LastToolAction extends EditorAction {

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.selectionMgr == EditorGlobals.actions) {
            return EditorGlobals.actions.switchToPreviousTool();
        }
        return false;
    }
}

