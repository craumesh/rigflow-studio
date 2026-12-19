package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class LoopEndAction extends EditorAction {

    public LoopEndAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.ui.dopesheet.loopEndFrame == -1.0f) {
            return false;
        }
        EditorGlobals.ui.dopesheet.dopesheet.timeline.setCurrentFrame(EditorGlobals.ui.dopesheet.loopEndFrame);
        return true;
    }
}

