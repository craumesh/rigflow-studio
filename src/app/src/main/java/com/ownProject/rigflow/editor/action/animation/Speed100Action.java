package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class Speed100Action extends EditorAction {

    public Speed100Action(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.playbackPanel.speed100Button.toggle();
        return true;
    }
}

