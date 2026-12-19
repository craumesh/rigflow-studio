package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class ExportAction extends EditorAction {

    public ExportAction(boolean alwaysEnabled) {
        super(alwaysEnabled);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.exportButton.toggle();
        return true;
    }
}

