package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.EditorViewManager;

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

