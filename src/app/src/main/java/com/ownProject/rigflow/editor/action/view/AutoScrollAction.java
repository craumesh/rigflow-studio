package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class AutoScrollAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.focusButton.toggle();
        return true;
    }
}

