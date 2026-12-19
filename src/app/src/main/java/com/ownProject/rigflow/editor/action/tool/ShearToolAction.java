package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ShearToolAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.shearButton.setChecked(true);
        return true;
    }
}

