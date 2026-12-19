package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class NudgeLeftByTenAction extends EditorAction {

    @Override
    public boolean execute() {
        return EditorGlobals.editor.selectionMgr.selectionBox.nudge(-10.0f, 0.0f, true);
    }
}

