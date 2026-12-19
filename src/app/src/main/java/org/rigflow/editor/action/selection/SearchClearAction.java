package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SearchClearAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.clearSearchButton.toggle();
        return true;
    }
}

