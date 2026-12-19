package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class OpenProjectAction extends EditorAction {

    public OpenProjectAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.openProjectButton.toggle();
        return true;
    }
}

