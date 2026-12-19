package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class VisibilityAction extends EditorAction {

    @Override
    public boolean execute() {
        UndoManager.beginGroup();
        EditorGlobals.ui.toggleSelectedVisibility();
        return true;
    }
}

