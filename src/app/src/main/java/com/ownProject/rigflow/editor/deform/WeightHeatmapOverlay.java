package com.ownProject.rigflow.editor.deform;

import com.badlogic.gdx.graphics.Color;

/**
 * Perceptual 5-stop weight heatmap overlay state and color ramp helper.
 * Disabled by default so existing viewport rendering is untouched.
 */
public final class WeightHeatmapOverlay {
    private static volatile boolean enabled = false;

    private static final float[] STOP_T = { 0.0f, 0.25f, 0.5f, 0.75f, 1.0f };
    private static final float[][] STOP_RGB = {
            { 0x1E / 255.0f, 0x29 / 255.0f, 0x3B / 255.0f }, // cold slate
            { 0x38 / 255.0f, 0xBD / 255.0f, 0xF8 / 255.0f }, // sky cyan
            { 0x22 / 255.0f, 0xC5 / 255.0f, 0x5E / 255.0f }, // emerald
            { 0xF5 / 255.0f, 0x9E / 255.0f, 0x0B / 255.0f }, // amber
            { 0xF4 / 255.0f, 0x3F / 255.0f, 0x5E / 255.0f }  // hot rose
    };

    private WeightHeatmapOverlay() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean next) {
        enabled = next;
    }

    public static boolean toggle() {
        enabled = !enabled;
        return enabled;
    }

    public static Color heatColor(float weight, Color out) {
        Color target = out != null ? out : new Color();
        float w = Float.isFinite(weight) ? Math.max(0.0f, Math.min(1.0f, weight)) : 0.0f;
        for (int i = 0; i < STOP_T.length - 1; i++) {
            float t0 = STOP_T[i];
            float t1 = STOP_T[i + 1];
            if (w <= t1) {
                float alpha = (w - t0) / (t1 - t0);
                float r = STOP_RGB[i][0] + (STOP_RGB[i + 1][0] - STOP_RGB[i][0]) * alpha;
                float g = STOP_RGB[i][1] + (STOP_RGB[i + 1][1] - STOP_RGB[i][1]) * alpha;
                float b = STOP_RGB[i][2] + (STOP_RGB[i + 1][2] - STOP_RGB[i][2]) * alpha;
                return target.set(r, g, b, 1.0f);
            }
        }
        return target.set(STOP_RGB[4][0], STOP_RGB[4][1], STOP_RGB[4][2], 1.0f);
    }
}
