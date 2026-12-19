package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class RulersAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.rulersButton.toggle();
        return true;
    }
}

