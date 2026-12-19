package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

