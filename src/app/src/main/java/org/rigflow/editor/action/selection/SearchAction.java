package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SearchAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.stage.setKeyboardFocus(EditorGlobals.tree.searchField);
        EditorGlobals.tree.searchField.selectAll();
        return true;
    }
}

