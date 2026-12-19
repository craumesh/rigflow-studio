package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class DopesheetFilterAction extends EditorAction {

    public DopesheetFilterAction(int value) {
        super(value);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.dopesheetFilterPanel.toggle();
        return true;
    }
}

