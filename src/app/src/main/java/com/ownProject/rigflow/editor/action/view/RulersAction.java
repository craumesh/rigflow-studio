package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class RulersAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.rulersButton.toggle();
        return true;
    }
}

