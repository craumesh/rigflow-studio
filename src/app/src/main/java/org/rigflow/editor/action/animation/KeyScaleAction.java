package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class KeyScaleAction extends EditorAction {

    public KeyScaleAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        EditorGlobals.ui.mainToolbar.scaleKeyButton.toggle();
        return true;
    }
}

