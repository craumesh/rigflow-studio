package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.DiagnosticContext;
import org.rigflow.editor.app.EditorGlobals;

public final class RedoAction extends EditorAction {

    @Override
    public boolean execute() {
        DiagnosticContext.isLoggingSuspended = true;
        try {
            EditorGlobals.ui.titleBarPanel.titleRedoButton.toggle();
            EditorGlobals.ui.titleBarPanel.titleRedoButton.getClickListener().setVisualPressed(true);
        }
        finally {
            DiagnosticContext.isLoggingSuspended = false;
        }
        return true;
    }
}

