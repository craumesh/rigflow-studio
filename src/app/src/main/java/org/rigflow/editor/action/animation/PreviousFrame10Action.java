package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class PreviousFrame10Action extends EditorAction {

    public PreviousFrame10Action(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        for (int j = 0; j < 10; ++j) {
            EditorGlobals.ui.dopesheet.dopesheet.timeline.stepBackward();
        }
        return true;
    }
}

