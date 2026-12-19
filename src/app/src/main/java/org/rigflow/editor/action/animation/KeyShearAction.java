package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class KeyShearAction extends EditorAction {

    public KeyShearAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        EditorGlobals.ui.mainToolbar.shearKeyButton.toggle();
        return true;
    }
}

