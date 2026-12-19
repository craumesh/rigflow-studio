package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.packer.ui.TexturePackerDialog;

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

