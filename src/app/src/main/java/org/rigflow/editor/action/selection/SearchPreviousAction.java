package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SearchPreviousAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.searchPrevButton.getClickListener().setVisualPressed(true);
        EditorGlobals.tree.searchPrevButton.toggle();
        return true;
    }
}

