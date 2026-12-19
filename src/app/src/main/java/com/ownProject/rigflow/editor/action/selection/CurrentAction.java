package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class CurrentAction extends EditorAction {

    public CurrentAction(int value) {
        super(value);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.autoScrollButton.toggle();
        return true;
    }
}

