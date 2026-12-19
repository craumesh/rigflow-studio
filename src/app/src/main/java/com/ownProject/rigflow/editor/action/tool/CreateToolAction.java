package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class CreateToolAction extends EditorAction {

    public CreateToolAction(int index) {
        super(index);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.mainToolbar.createButton.setChecked(true);
        return true;
    }
}

