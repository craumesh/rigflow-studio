package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class NudgeRightByTenAction extends EditorAction {

    @Override
    public boolean execute() {
        return EditorGlobals.editor.selectionMgr.selectionBox.nudge(10.0f, 0.0f, true);
    }
}

