package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SearchNextAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.searchNextButton.getClickListener().setVisualPressed(true);
        EditorGlobals.tree.searchNextButton.toggle();
        return true;
    }
}

