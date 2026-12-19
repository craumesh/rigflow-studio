package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class ImportDataAction extends EditorAction {

    public ImportDataAction(boolean global) {
        super(global);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.importDataButton.toggle();
        return true;
    }
}

