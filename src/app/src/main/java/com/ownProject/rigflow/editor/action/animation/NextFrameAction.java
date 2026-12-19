package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class NextFrameAction extends EditorAction {

    public NextFrameAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.stepForward();
        return true;
    }
}

