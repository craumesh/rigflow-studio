package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

