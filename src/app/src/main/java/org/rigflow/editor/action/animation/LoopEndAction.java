package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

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

