package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ZoomToActualSizeAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.viewportZoomPanel.zoomResetButton.toggle();
        return true;
    }
}

