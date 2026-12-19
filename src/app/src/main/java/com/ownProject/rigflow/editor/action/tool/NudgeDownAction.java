package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class NudgeDownAction extends EditorAction {

    @Override
    public boolean execute() {
        return EditorGlobals.editor.selectionMgr.selectionBox.nudge(0.0f, -1.0f, true);
    }
}

