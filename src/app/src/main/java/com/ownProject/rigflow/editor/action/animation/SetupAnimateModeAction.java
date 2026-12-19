package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SetupAnimateModeAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.setupButton.toggle();
        return true;
    }
}

