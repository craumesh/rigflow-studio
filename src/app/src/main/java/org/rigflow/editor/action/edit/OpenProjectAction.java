package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

