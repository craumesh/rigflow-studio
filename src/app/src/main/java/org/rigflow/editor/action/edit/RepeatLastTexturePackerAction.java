package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.packer.ui.TexturePackerDialog;

public final class RepeatLastTexturePackerAction extends EditorAction {

    public RepeatLastTexturePackerAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        TexturePackerDialog texturePackerDialog = EditorGlobals.ui.mainMenu.texturePackerDialog;
        texturePackerDialog.show(EditorGlobals.stage);
        texturePackerDialog.result(Boolean.TRUE);
        texturePackerDialog.hide(null);
        return true;
    }
}

