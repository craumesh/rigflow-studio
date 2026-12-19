package com.ownProject.rigflow.editor.ui.inspector;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.viewport.LineRenderer;

/**
 * Compact anti-aliased Bezier/Linear/Stepped curve preview widget for {@link InspectorEasingCard}.
 */
final class EasingCurvePreviewWidget extends Widget {
    private static final Color GRID_COLOR = new Color(UiTheme.OBSIDIAN.graph.gridLine);
    private static final Color BASELINE_COLOR = new Color(UiTheme.OBSIDIAN.graph.majorGridLine);
    private static final Color HANDLE_STEM_COLOR = new Color(0x64748BFF);
    private static final Color INACTIVE_CURVE_COLOR = new Color(0x64748BFF);

    private final Drawable panelBg;
    private boolean hasKey;
    private CurveType curveType = CurveType.linear;
    private float cx1 = 0.25f;
    private float cy1 = 0.0f;
    private float cx2 = 0.75f;
    private float cy2 = 1.0f;

    EasingCurvePreviewWidget() {
        this.panelBg = EditorGlobals.skin.getDrawable("bg-panel");
    }

    void setCurve(boolean hasKey, CurveType curveType, float cx1, float cy1, float cx2, float cy2) {
        this.hasKey = hasKey;
        this.curveType = curveType == null ? CurveType.linear : curveType;
        this.cx1 = cx1;
        this.cy1 = cy1;
        this.cx2 = cx2;
        this.cy2 = cy2;
    }

    @Override
    public float getPrefWidth() {
        return 180.0f;
    }

    @Override
    public float getPrefHeight() {
        return 68.0f;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        super.draw(batch, parentAlpha);
        float x = this.getX();
        float y = this.getY();
        float w = this.getWidth();
        float h = this.getHeight();
        if (w <= 4.0f || h <= 4.0f) {
            return;
        }
        batch.setColor(1.0f, 1.0f, 1.0f, parentAlpha);
        this.panelBg.draw(batch, x, y, w, h);

        float padX = 12.0f;
        float padY = 9.0f;
        float plotW = Math.max(8.0f, w - padX * 2.0f);
        float plotH = Math.max(8.0f, h - padY * 2.0f);
        float plotX0 = x + padX;
        float plotYMin = -0.22f;
        float plotYMax = 1.22f;
        float plotYRange = plotYMax - plotYMin;

        float sx0 = plotX0;
        float sx1 = plotX0 + plotW;
        float sy0 = y + padY + (0.0f - plotYMin) / plotYRange * plotH;
        float sy1 = y + padY + (1.0f - plotYMin) / plotYRange * plotH;

        float hx1 = plotX0 + this.cx1 * plotW;
        float hy1 = y + padY + (this.cy1 - plotYMin) / plotYRange * plotH;
        float hx2 = plotX0 + this.cx2 * plotW;
        float hy2 = y + padY + (this.cy2 - plotYMin) / plotYRange * plotH;

        if (EditorGlobals.viewport != null && EditorGlobals.viewport.shapeRenderer != null) {
            batch.end();
            ShapeRenderer shapes = EditorGlobals.viewport.shapeRenderer;
            shapes.setProjectionMatrix(batch.getProjectionMatrix());
            shapes.setTransformMatrix(batch.getTransformMatrix());
            shapes.begin(ShapeType.Line);
            shapes.setColor(GRID_COLOR.r, GRID_COLOR.g, GRID_COLOR.b, GRID_COLOR.a * parentAlpha);
            for (int step = 1; step <= 3; step++) {
                float gx = plotX0 + plotW * (step / 4.0f);
                shapes.line(gx, y + 3.0f, gx, y + h - 3.0f);
            }
            shapes.setColor(BASELINE_COLOR.r, BASELINE_COLOR.g, BASELINE_COLOR.b, BASELINE_COLOR.a * parentAlpha);
            shapes.line(plotX0 - 4.0f, sy0, sx1 + 4.0f, sy0);
            shapes.line(plotX0 - 4.0f, sy1, sx1 + 4.0f, sy1);
            shapes.line(sx0, sy0, sx1, sy1);
            if (this.hasKey && this.curveType == CurveType.curve) {
                shapes.setColor(HANDLE_STEM_COLOR.r, HANDLE_STEM_COLOR.g, HANDLE_STEM_COLOR.b, 0.85f * parentAlpha);
                shapes.line(sx0, sy0, hx1, hy1);
                shapes.line(sx1, sy1, hx2, hy2);
            }
            shapes.end();
            batch.begin();
        }

        Color accent = this.hasKey ? UiTheme.current().accentAnimate : INACTIVE_CURVE_COLOR;
        if (batch instanceof LineRenderer lr) {
            lr.setColor(accent.r, accent.g, accent.b, accent.a * parentAlpha);
            if (this.curveType == CurveType.stepped) {
                lr.drawLine(sx0, sy0, sx1, sy0, 2.0f, false);
                lr.drawLine(sx1, sy0, sx1, sy1, 2.0f, false);
            } else if (this.curveType == CurveType.curve) {
                lr.drawCurve(sx0, sy0, hx1, hy1, hx2, hy2, sx1, sy1, 24, 2.0f);
                if (this.hasKey) {
                    lr.setColor(UiTheme.current().textPrimary);
                    lr.drawCircle(hx1, hy1, 2.4f, 12, 1.5f);
                    lr.drawCircle(hx2, hy2, 2.4f, 12, 1.5f);
                }
            } else {
                lr.drawLine(sx0, sy0, sx1, sy1, 2.0f, false);
            }
        }
    }
}
