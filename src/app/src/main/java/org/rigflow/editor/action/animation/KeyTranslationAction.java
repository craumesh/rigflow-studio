package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class KeyTranslationAction extends EditorAction {

    public KeyTranslationAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        EditorGlobals.ui.mainToolbar.translateKeyButton.toggle();
        return true;
    }
}

