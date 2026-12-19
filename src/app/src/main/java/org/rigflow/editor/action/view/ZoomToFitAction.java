package org.rigflow.editor.action.view;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class ZoomToFitAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.ui.topBar.viewportZoomPanel.zoomFitButton.toggle();
        return true;
    }
}

