package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SpeedSlowerAction extends EditorAction {

    public SpeedSlowerAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorGlobals.ui.playbackPanel.playbackspeedSlider.setValue(Math.round(EditorGlobals.ui.playbackPanel.playbackspeedSlider.value * 0.9f));
        return true;
    }
}

