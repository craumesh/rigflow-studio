package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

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

