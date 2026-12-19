package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SelectDopesheetBonesAction extends EditorAction {

    public SelectDopesheetBonesAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.selectBonesButton.toggle();
        return true;
    }
}

