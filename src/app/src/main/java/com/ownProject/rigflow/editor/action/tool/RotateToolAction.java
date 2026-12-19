package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class RotateToolAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.rotateButton.setChecked(true);
        return true;
    }
}

