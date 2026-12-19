package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class NudgeDownAction extends EditorAction {

    @Override
    public boolean execute() {
        return EditorGlobals.editor.selectionMgr.selectionBox.nudge(0.0f, -1.0f, true);
    }
}

