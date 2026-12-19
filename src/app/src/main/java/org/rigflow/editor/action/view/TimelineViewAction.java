package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.EditorViewManager;

public final class TimelineViewAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorViewManager.showView(EditorView.timeline);
        return true;
    }
}

