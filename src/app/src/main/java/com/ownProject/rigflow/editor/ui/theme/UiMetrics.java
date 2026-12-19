package com.ownProject.rigflow.editor.ui.theme;

import com.ownProject.rigflow.editor.app.EditorGlobals;

/**
 * Shared spacing, sizing, and layout metrics for the Obsidian Studio UI.
 * Centralizing dimensions avoids drifting magic numbers across titlebar, splitpanes,
 * modals, tool rails, and property inspectors.
 */
public final class UiMetrics {
    /** Current titlebar hit/padding height (40 px). */
    public static float TITLE_BAR_HEIGHT = 40.0f;

    public static final float TOOL_RAIL_WIDTH = 46.0f;
    public static final float STATUS_BAR_HEIGHT = 26.0f;
    public static final float TAB_HEIGHT = 30.0f;
    public static final float MODAL_HEADER_HEIGHT = 44.0f;
    public static final float MODAL_FOOTER_HEIGHT = 50.0f;
    public static final float SIDEBAR_DEFAULT_WIDTH = 320.0f;
    public static final float INSPECTOR_LABEL_WIDTH = 96.0f;
    public static final float ROW_HEIGHT = 24.0f;

    public static final float SPACE_XS = 4.0f;
    public static final float SPACE_SM = 6.0f;
    public static final float SPACE_MD = 10.0f;
    public static final float SPACE_LG = 16.0f;
    public static final float SPACE_XL = 24.0f;

    public static final float RADIUS_SM = 4.0f;
    public static final float RADIUS_MD = 6.0f;
    public static final float RADIUS_LG = 10.0f;

    private UiMetrics() {
    }

    public static float scaled(float px) {
        float scale = EditorGlobals.rowHeightScale > 0.0f ? EditorGlobals.rowHeightScale : 1.0f;
        return Math.round(px * Math.max(0.5f, scale));
    }
}
