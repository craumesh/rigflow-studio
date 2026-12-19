package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SteppedAction extends EditorAction {

    public SteppedAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.playbackPanel.steppedButton.toggle();
        return true;
    }
}

