package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.viewport.ViewportZoomPanel;

public final class PanDragAction extends EditorAction {
    private ViewportZoomPanel viewportZoomPanel;

    @Override
    public boolean execute() {
        EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget = null;
        this.viewportZoomPanel = ViewportZoomPanel.getActiveZoomPanel();
        this.viewportZoomPanel.setPanMode(true, false, false);
        return true;
    }

    @Override
    public void release() {
        this.viewportZoomPanel.setPanMode(false, false, false);
        EditorGlobals.editor.selectionMgr.updateHover();
    }
}

