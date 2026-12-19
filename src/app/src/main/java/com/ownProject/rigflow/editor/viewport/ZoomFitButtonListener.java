package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class ZoomFitButtonListener extends ChangeListener {
    final ViewportZoomPanel zoomPanel;

    ZoomFitButtonListener(ViewportZoomPanel panel) {
        this.zoomPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (this.zoomPanel.actor.getActions().notEmpty()) {
            return;
        }
        float startX = this.zoomPanel.orthographicCamera.position.x;
        float startY = this.zoomPanel.orthographicCamera.position.y;
        float[] boundsRaw = this.zoomPanel.computeFitBounds();
        boundsRaw[2] = boundsRaw[2] / EditorGlobals.editor.uiScale;
        boundsRaw[3] = boundsRaw[3] / EditorGlobals.editor.uiScale;
        Vector2 viewportOrigin = this.zoomPanel.actor.localToStageCoordinates(EditorGlobals.tempVec2B.set(0.0f, 0.0f));
        viewportOrigin.x += this.zoomPanel.getHorizontalMargin();
        viewportOrigin.y += 0.0f + this.zoomPanel.getBottomMargin() + 15.0f;
        viewportOrigin.scl(EditorGlobals.editor.uiScale);
        float availableWidth = this.zoomPanel.actor.getWidth() - (this.zoomPanel.getHorizontalMargin() + 5.0f);
        float availableHeight = this.zoomPanel.actor.getHeight() - (0.0f * EditorGlobals.editor.uiScale + 50.0f);
        float targetZoom = MathUtils.clamp(boundsRaw[2] / availableWidth, 0.02f, this.zoomPanel.maxZoom);
        float zoomY = MathUtils.clamp(boundsRaw[3] / availableHeight, 0.02f, this.zoomPanel.maxZoom);
        targetZoom = Math.max(targetZoom, zoomY);
        Vector2 centerOffset = this.zoomPanel.computeCenterOffset(1.0f);
        availableWidth = boundsRaw[0] + boundsRaw[2] / 2.0f + ((Gdx.graphics.getWidth() / 2) - availableWidth / 2.0f - viewportOrigin.x + centerOffset.x) * targetZoom;
        float targetY = boundsRaw[1] + boundsRaw[3] / 2.0f + ((Gdx.graphics.getHeight() / 2) - viewportOrigin.y - availableHeight / 2.0f + centerOffset.y) * targetZoom;
        this.zoomPanel.adjustPositionOnZoom = false;
        this.zoomPanel.editorZoomSlider.setValue(this.zoomPanel.maxZoom - targetZoom);
        if (this.zoomPanel.zoomAnimTime > 0.0f) {
            this.zoomPanel.zoomAnimTime = 0.5f;
        }
        this.zoomPanel.actor.addAction(new ViewportZoomFitAction(this, 0.5f, startX, availableWidth, startY, targetY));
    }

    static final class ViewportZoomFitAction extends TemporalAction {
        private float startX;
        private float endX;
        private float startY;
        private float endY;
        private ZoomFitButtonListener zoomFitListener;

        ViewportZoomFitAction(ZoomFitButtonListener listener, float duration, float fromX, float toX, float fromY, float toY) {
            super(duration);
            this.zoomFitListener = listener;
            this.startX = fromX;
            this.endX = toX;
            this.startY = fromY;
            this.endY = toY;
        }

        @Override
        public void update(float percent) {
            float posX = Interpolation.pow2Out.apply(this.startX, this.endX, percent);
            float posY = Interpolation.pow2Out.apply(this.startY, this.endY, percent);
            this.zoomFitListener.zoomPanel.orthographicCamera.position.set(posX, posY, 0.0f);
        }

        @Override
        public void end() {
            this.zoomFitListener.zoomPanel.adjustPositionOnZoom = true;
        }
    }
}
