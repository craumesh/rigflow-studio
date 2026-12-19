package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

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

