package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;

public final class AudioViewAction extends EditorAction {

    public AudioViewAction(int contextFlags) {
        super(contextFlags);
    }

    @Override
    public boolean execute() {
        EditorViewManager.showView(EditorView.audio);
        return true;
    }
}

