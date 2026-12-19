package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.ownProject.rigflow.editor.deform.WarpDeformer;

/**
 * Interactive viewport overlay for {@link WarpDeformer} control lattices.
 * Provides control-point hit-testing, drag updates, and line/handle rendering
 * with zero cost whenever no warp deformer is selected.
 */
public final class WarpCanvasOverlay {
    private static final Color GRID_COLOR = new Color(0x38BDF8AA);
    private static final Color HANDLE_COLOR = new Color(0xF8FAFCFF);
    private static final Color HANDLE_SELECTED_COLOR = new Color(0x22D3EEFF);

    private static WarpDeformer activeDeformer;
    private static int selectedControlIndex = -1;
    private static boolean dragging = false;

    private WarpCanvasOverlay() {}

    public static void setActiveDeformer(WarpDeformer deformer) {
        activeDeformer = deformer;
        selectedControlIndex = -1;
        dragging = false;
    }

    public static WarpDeformer activeDeformer() {
        return activeDeformer;
    }

    public static int selectedControlIndex() {
        return selectedControlIndex;
    }

    public static boolean isDragging() {
        return dragging;
    }

    public static boolean beginDrag(float worldX, float worldY, float pickRadius) {
        WarpDeformer d = activeDeformer;
        if (d == null || !d.enabled) {
            return false;
        }
        int idx = hitTestControlPoint(d, worldX, worldY, pickRadius);
        if (idx < 0) {
            return false;
        }
        selectedControlIndex = idx;
        dragging = true;
        return true;
    }

    public static boolean updateDrag(float worldX, float worldY) {
        if (!dragging || activeDeformer == null || selectedControlIndex < 0) {
            return false;
        }
        return dragControlPoint(activeDeformer, selectedControlIndex, worldX, worldY);
    }

    public static void endDrag() {
        dragging = false;
    }

    public static void clearSelection() {
        activeDeformer = null;
        selectedControlIndex = -1;
        dragging = false;
    }

    /** Returns the row-major control-point index within pickRadius, or -1 if none hit. */
    public static int hitTestControlPoint(WarpDeformer d, float worldX, float worldY, float pickRadius) {
        if (d == null || d.controlPoints == null) return -1;
        float bestDistSq = pickRadius * pickRadius;
        int bestIdx = -1;
        int count = d.cols * d.rows;
        for (int i = 0; i < count; i++) {
            float dx = d.controlPoints[i * 2] - worldX;
            float dy = d.controlPoints[i * 2 + 1] - worldY;
            float dSq = dx * dx + dy * dy;
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    public static boolean dragControlPoint(WarpDeformer d, int controlIndex, float newX, float newY) {
        if (d == null || d.controlPoints == null) return false;
        int count = d.cols * d.rows;
        if (controlIndex < 0 || controlIndex >= count) return false;
        d.controlPoints[controlIndex * 2] = newX;
        d.controlPoints[controlIndex * 2 + 1] = newY;
        selectedControlIndex = controlIndex;
        return true;
    }

    /** Draws the active warp lattice lines and handles; no-op when inactive. */
    public static void render(ShapeRenderer renderer, float handleRadius) {
        WarpDeformer d = activeDeformer;
        if (d == null || !d.enabled || renderer == null || d.controlPoints == null) {
            return;
        }
        renderer.begin(ShapeRenderer.ShapeType.Line);
        renderer.setColor(GRID_COLOR);
        for (int r = 0; r < d.rows; r++) {
            for (int c = 0; c < d.cols; c++) {
                int i = (r * d.cols + c) * 2;
                float x = d.controlPoints[i];
                float y = d.controlPoints[i + 1];
                if (c + 1 < d.cols) {
                    int ni = (r * d.cols + (c + 1)) * 2;
                    renderer.line(x, y, d.controlPoints[ni], d.controlPoints[ni + 1]);
                }
                if (r + 1 < d.rows) {
                    int ni = ((r + 1) * d.cols + c) * 2;
                    renderer.line(x, y, d.controlPoints[ni], d.controlPoints[ni + 1]);
                }
            }
        }
        renderer.end();

        renderer.begin(ShapeRenderer.ShapeType.Filled);
        int count = d.cols * d.rows;
        for (int idx = 0; idx < count; idx++) {
            renderer.setColor(idx == selectedControlIndex ? HANDLE_SELECTED_COLOR : HANDLE_COLOR);
            renderer.circle(d.controlPoints[idx * 2], d.controlPoints[idx * 2 + 1], handleRadius, 10);
        }
        renderer.end();
    }
}
