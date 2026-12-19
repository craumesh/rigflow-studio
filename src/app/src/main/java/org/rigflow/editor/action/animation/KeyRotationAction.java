package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class KeyRotationAction extends EditorAction {

    public KeyRotationAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        EditorGlobals.ui.mainToolbar.rotateKeyButton.toggle();
        return true;
    }
}

