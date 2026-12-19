package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.EditorViewManager;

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

