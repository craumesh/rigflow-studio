package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;

public final class GraphViewAction extends EditorAction {

    public GraphViewAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        EditorViewManager.showView(EditorView.graph);
        return true;
    }
}

