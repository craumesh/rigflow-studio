package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.DiagnosticContext;
import org.rigflow.editor.app.EditorGlobals;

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

