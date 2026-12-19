package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

