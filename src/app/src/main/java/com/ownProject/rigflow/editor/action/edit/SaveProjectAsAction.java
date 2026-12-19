package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SaveProjectAsAction extends EditorAction {

    public SaveProjectAsAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.saveProjectAsButton.toggle();
        return true;
    }
}

