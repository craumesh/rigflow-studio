package com.ownProject.rigflow.editor.live;

import com.badlogic.gdx.graphics.Color;

/**
 * Optional post-processing and OBS/broadcast capture output settings.
 * All effects and background overrides default to disabled/NORMAL so normal editor rendering
 * incurs zero overhead and zero visual change.
 */
public final class StagePostProcessConfig {
    public enum OutputMode {
        NORMAL,
        TRANSPARENT_ALPHA,
        CHROMA_GREEN,
        CHROMA_MAGENTA
    }

    private static final StagePostProcessConfig ACTIVE = new StagePostProcessConfig();

    public boolean enabled = false;
    public boolean bloomEnabled = false;
    public float bloomThreshold = 0.75f;
    public float bloomIntensity = 0.35f;
    public boolean outlineEnabled = false;
    public float outlineThickness = 1.5f;
    public Color outlineColor = new Color(0x22D3EEFF);
    public OutputMode outputMode = OutputMode.NORMAL;
    public boolean obsVirtualCamHint = false;

    public static StagePostProcessConfig active() {
        return ACTIVE;
    }

    public static boolean isOverrideBackgroundActive() {
        return ACTIVE.outputMode != OutputMode.NORMAL;
    }

    public Color clearColorForMode() {
        return switch (this.outputMode) {
            case TRANSPARENT_ALPHA -> new Color(0.0f, 0.0f, 0.0f, 0.0f);
            case CHROMA_GREEN -> new Color(0.0f, 1.0f, 0.0f, 1.0f);
            case CHROMA_MAGENTA -> new Color(1.0f, 0.0f, 1.0f, 1.0f);
            case NORMAL -> new Color(0x4F4F4FFF);
        };
    }

    public void resetDefaults() {
        this.enabled = false;
        this.bloomEnabled = false;
        this.bloomThreshold = 0.75f;
        this.bloomIntensity = 0.35f;
        this.outlineEnabled = false;
        this.outlineThickness = 1.5f;
        this.outlineColor = new Color(0x22D3EEFF);
        this.outputMode = OutputMode.NORMAL;
        this.obsVirtualCamHint = false;
    }
}
