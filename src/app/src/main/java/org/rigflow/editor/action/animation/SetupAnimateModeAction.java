package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class SetupAnimateModeAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.setupButton.toggle();
        return true;
    }
}

