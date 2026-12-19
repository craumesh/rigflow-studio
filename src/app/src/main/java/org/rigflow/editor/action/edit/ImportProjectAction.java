package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

