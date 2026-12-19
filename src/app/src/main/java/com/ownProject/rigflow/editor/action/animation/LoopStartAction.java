package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class LoopStartAction extends EditorAction {

    public LoopStartAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.ui.dopesheet.loopStartFrame == -1.0f) {
            return false;
        }
        EditorGlobals.ui.dopesheet.dopesheet.timeline.setCurrentFrame(EditorGlobals.ui.dopesheet.loopStartFrame);
        return true;
    }
}

