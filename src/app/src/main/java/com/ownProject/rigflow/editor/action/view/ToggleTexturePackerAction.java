package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ToggleTexturePackerAction extends EditorAction {

    public ToggleTexturePackerAction(boolean enabled) {
        super(enabled);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.texturePackerButton.toggle();
        return true;
    }
}

