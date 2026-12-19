package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;

public final class PlaybackViewAction extends EditorAction {

    public PlaybackViewAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorViewManager.showView(EditorView.playback);
        return true;
    }
}

