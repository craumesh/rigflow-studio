package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ScrollToSelectedAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.tree.scrollToSelection(true);
        return true;
    }
}

