package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ToggleMainMenuAction extends EditorAction {

    public ToggleMainMenuAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.ui.mainMenu.isHidden) {
            EditorGlobals.ui.titleBarPanel.openMainMenu();
        } else {
            EditorGlobals.ui.mainMenu.hideMenu();
        }
        return true;
    }
}

