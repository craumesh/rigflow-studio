package com.ownProject.rigflow.editor.graph;

import com.ownProject.rigflow.editor.runtime.animation.CurveType;

/**
 * Standard animation easing presets with headless cubic Bezier evaluation for RigFlow Studio.
 */
public enum EasingPreset {
    LINEAR("Linear", CurveType.linear, 0.0f, 0.0f, 1.0f, 1.0f),
    STEPPED("Stepped", CurveType.stepped, 0.0f, 0.0f, 1.0f, 1.0f),
    EASE_OUT("Ease Out", CurveType.curve, 0.0f, 0.0f, 0.25f, 1.0f),
    EASE_IN_OUT("Ease In-Out", CurveType.curve, 0.42f, 0.0f, 0.58f, 1.0f),
    SNAPPY("Snappy", CurveType.curve, 0.18f, 0.89f, 0.32f, 1.15f);

    public final String displayName;
    public final CurveType curveType;
    public final float cx1;
    public final float cy1;
    public final float cx2;
    public final float cy2;

    EasingPreset(String displayName, CurveType curveType, float cx1, float cy1, float cx2, float cy2) {
        this.displayName = displayName;
        this.curveType = curveType;
        this.cx1 = cx1;
        this.cy1 = cy1;
        this.cx2 = cx2;
        this.cy2 = cy2;
    }

    public float evaluate(float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        if (this.curveType == CurveType.linear) {
            return clamped;
        }
        if (this.curveType == CurveType.stepped) {
            return clamped >= 1.0f ? 1.0f : 0.0f;
        }
        return evaluateBezierY(clamped, this.cx1, this.cy1, this.cx2, this.cy2);
    }

    public static float evaluateBezierY(float t, float cx1, float cy1, float cx2, float cy2) {
        float targetX = Math.max(0.0f, Math.min(1.0f, t));
        if (targetX <= 0.0f) {
            return 0.0f;
        }
        if (targetX >= 1.0f) {
            return 1.0f;
        }
        float low = 0.0f;
        float high = 1.0f;
        float u = targetX;
        for (int i = 0; i < 12; i++) {
            u = 0.5f * (low + high);
            float x = cubic(u, cx1, cx2);
            if (x < targetX) {
                low = u;
            } else {
                high = u;
            }
        }
        u = 0.5f * (low + high);
        return cubic(u, cy1, cy2);
    }

    private static float cubic(float u, float p1, float p2) {
        float inv = 1.0f - u;
        return 3.0f * inv * inv * u * p1 + 3.0f * inv * u * u * p2 + u * u * u;
    }

    public static EasingPreset matchKey(CurveType type, float cx1, float cy1, float cx2, float cy2) {
        if (type == null) {
            return null;
        }
        if (type == CurveType.linear) {
            return LINEAR;
        }
        if (type == CurveType.stepped) {
            return STEPPED;
        }
        for (EasingPreset preset : values()) {
            if (preset.curveType == CurveType.curve
                    && Math.abs(preset.cx1 - cx1) <= 0.02f
                    && Math.abs(preset.cy1 - cy1) <= 0.02f
                    && Math.abs(preset.cx2 - cx2) <= 0.02f
                    && Math.abs(preset.cy2 - cy2) <= 0.02f) {
                return preset;
            }
        }
        return null;
    }
}
