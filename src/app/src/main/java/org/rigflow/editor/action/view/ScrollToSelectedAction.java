package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class ScrollToSelectedAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.scrollToSelection(true);
        return true;
    }
}

