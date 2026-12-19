package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SearchPreviousAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.searchPrevButton.getClickListener().setVisualPressed(true);
        EditorGlobals.tree.searchPrevButton.toggle();
        return true;
    }
}

