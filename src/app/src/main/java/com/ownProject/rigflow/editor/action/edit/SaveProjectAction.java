package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SaveProjectAction extends EditorAction {

    public SaveProjectAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.saveProjectButton.toggle();
        return true;
    }
}

