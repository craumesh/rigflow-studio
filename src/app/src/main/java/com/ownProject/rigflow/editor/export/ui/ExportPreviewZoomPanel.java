package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.viewport.ViewportZoomPanel;

final class ExportPreviewZoomPanel extends ViewportZoomPanel {
    private ExportPreviewPanel exportPreviewPanel;

    ExportPreviewZoomPanel(ExportPreviewPanel panel, Actor actor, OrthographicCamera orthographicCamera) {
        super(actor, orthographicCamera);
        this.exportPreviewPanel = panel;
    }

    @Override
    public boolean isPanButton(int button) {
        return EditorGlobals.isRightButton(button) || EditorGlobals.isLeftButton(button);
    }

    @Override
    public boolean canScrollZoom() {
        return EditorGlobals.ui.getTopDialog() == this.exportPreviewPanel.parentDialog;
    }

    @Override
    public float[] computeFitBounds() {
        this.exportPreviewPanel.zoomBounds[0] = -EditorGlobals.floorSnap(this.exportPreviewPanel.boundsWidth / 2.0f);
        this.exportPreviewPanel.zoomBounds[1] = -EditorGlobals.floorSnap(this.exportPreviewPanel.boundsHeight / 2.0f);
        this.exportPreviewPanel.zoomBounds[2] = this.exportPreviewPanel.boundsWidth;
        this.exportPreviewPanel.zoomBounds[3] = this.exportPreviewPanel.boundsHeight;
        return this.exportPreviewPanel.zoomBounds;
    }

    @Override
    public float getHorizontalMargin() {
        return 30.0f;
    }

    @Override
    public float getBottomMargin() {
        return 26.0f;
    }
}

