package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.ShowOpenProjectDialogTask;

public final class OpenProjectBrowseAction extends EditorAction {

    public OpenProjectBrowseAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.runIfSaved(new ShowOpenProjectDialogTask());
        return true;
    }
}

