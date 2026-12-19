package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class PlayBackwardAction extends EditorAction {

    public PlayBackwardAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.toggle();
        return true;
    }
}

