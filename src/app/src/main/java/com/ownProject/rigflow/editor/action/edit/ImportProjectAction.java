package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ImportProjectAction extends EditorAction {

    public ImportProjectAction(boolean global) {
        super(global);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.importProjectButton.toggle();
        return true;
    }
}

