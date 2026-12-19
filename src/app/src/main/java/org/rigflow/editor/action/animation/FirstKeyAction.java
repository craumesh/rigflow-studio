package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class FirstKeyAction extends EditorAction {

    public FirstKeyAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.keyFirstButton.toggle();
        return true;
    }
}

