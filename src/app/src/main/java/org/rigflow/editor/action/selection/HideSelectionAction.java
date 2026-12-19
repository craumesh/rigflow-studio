package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class HideSelectionAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.viewport.hideSelection = !EditorGlobals.viewport.hideSelection;
        return true;
    }
}

