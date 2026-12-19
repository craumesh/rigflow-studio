package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class UndoAction extends EditorAction {

    @Override
    public boolean execute() {
        DiagnosticContext.isLoggingSuspended = true;
        try {
            EditorGlobals.ui.titleBarPanel.titleUndoButton.toggle();
            EditorGlobals.ui.titleBarPanel.titleUndoButton.getClickListener().setVisualPressed(true);
        }
        finally {
            DiagnosticContext.isLoggingSuspended = false;
        }
        return true;
    }
}

