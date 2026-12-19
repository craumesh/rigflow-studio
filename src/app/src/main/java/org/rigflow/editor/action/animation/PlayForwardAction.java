package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class PlayForwardAction extends EditorAction {

    public PlayForwardAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.toggle();
        return true;
    }
}

