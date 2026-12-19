package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.undo.UndoManager;

public final class VisibilityAction extends EditorAction {

    @Override
    public boolean execute() {
        UndoManager.beginGroup();
        EditorGlobals.ui.toggleSelectedVisibility();
        return true;
    }
}

