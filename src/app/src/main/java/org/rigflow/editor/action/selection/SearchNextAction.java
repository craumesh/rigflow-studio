package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SearchNextAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.searchNextButton.getClickListener().setVisualPressed(true);
        EditorGlobals.tree.searchNextButton.toggle();
        return true;
    }
}

