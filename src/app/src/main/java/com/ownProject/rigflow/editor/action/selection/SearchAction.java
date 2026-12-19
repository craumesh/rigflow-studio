package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SearchAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.stage.setKeyboardFocus(EditorGlobals.tree.searchField);
        EditorGlobals.tree.searchField.selectAll();
        return true;
    }
}

