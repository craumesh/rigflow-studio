package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class AutoScrollAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.focusButton.toggle();
        return true;
    }
}

