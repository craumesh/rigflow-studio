package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.ui.dialog.ShowOpenProjectDialogTask;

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

