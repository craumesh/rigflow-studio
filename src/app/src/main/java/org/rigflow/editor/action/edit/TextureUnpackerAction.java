package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

