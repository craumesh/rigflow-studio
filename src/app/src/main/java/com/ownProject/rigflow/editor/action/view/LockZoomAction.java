package com.ownProject.rigflow.editor.action.view;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.viewport.ViewportZoomPanel;

public final class LockZoomAction extends EditorAction {

    @Override
    public boolean execute() {
        ViewportZoomPanel zoomPanel = EditorGlobals.ui.topBar.viewportZoomPanel;
        EditorGlobals.ui.topBar.viewportZoomPanel.zoomEnabled = !zoomPanel.zoomEnabled;
        boolean disabled = !zoomPanel.zoomEnabled;
        Actor control = zoomPanel.editorZoomSlider;
        zoomPanel.editorZoomSlider.setDisabled(disabled);
        disabled = !zoomPanel.zoomEnabled;
        control = zoomPanel.zoomResetButton;
        zoomPanel.zoomResetButton.setDisabled(disabled);
        disabled = !zoomPanel.zoomEnabled;
        control = zoomPanel.zoomFitButton;
        zoomPanel.zoomFitButton.setDisabled(disabled);
        return true;
    }
}

