package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SearchClearAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.clearSearchButton.toggle();
        return true;
    }
}

