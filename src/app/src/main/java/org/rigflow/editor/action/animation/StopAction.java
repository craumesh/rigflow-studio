package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class StopAction extends EditorAction {

    public StopAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.setChecked(false);
        return true;
    }
}

