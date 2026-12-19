package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ZoomToFitAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.viewportZoomPanel.zoomFitButton.toggle();
        return true;
    }
}

