package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class LocalAxesAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.localButton.toggle();
        return true;
    }
}

