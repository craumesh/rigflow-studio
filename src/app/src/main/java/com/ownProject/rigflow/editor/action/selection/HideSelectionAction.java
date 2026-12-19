package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class HideSelectionAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.viewport.hideSelection = !EditorGlobals.viewport.hideSelection;
        return true;
    }
}

