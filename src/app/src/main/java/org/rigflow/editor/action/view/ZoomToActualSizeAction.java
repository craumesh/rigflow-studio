package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class ZoomToActualSizeAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.viewportZoomPanel.zoomResetButton.toggle();
        return true;
    }
}

