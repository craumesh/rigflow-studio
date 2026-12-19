package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class NextTenFramesAction extends EditorAction {

    public NextTenFramesAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        for (int j = 0; j < 10; ++j) {
            EditorGlobals.ui.dopesheet.dopesheet.timeline.stepForward();
        }
        return true;
    }
}

