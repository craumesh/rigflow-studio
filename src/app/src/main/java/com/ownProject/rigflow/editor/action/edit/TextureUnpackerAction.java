package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class TextureUnpackerAction extends EditorAction {

    public TextureUnpackerAction(boolean enabled) {
        super(enabled);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainMenu.textureUnpackerButton.toggle();
        return true;
    }
}

