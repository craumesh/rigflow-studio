package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SpeedFasterAction extends EditorAction {

    public SpeedFasterAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.playbackPanel.playbackspeedSlider.setValue(Math.round(EditorGlobals.ui.playbackPanel.playbackspeedSlider.value * 1.1111112f));
        return true;
    }
}

