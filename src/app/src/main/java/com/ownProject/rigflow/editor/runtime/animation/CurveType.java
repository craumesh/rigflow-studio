package com.ownProject.rigflow.editor.runtime.animation;

public enum CurveType {
    linear,
    curve,
    stepped;

    private CurveType() {
    }

    public static CurveType fromCurveValue(float curveValue) {
        if (curveValue == 0.0f) {
            return linear;
        }
        if (curveValue == 1.0f) {
            return stepped;
        }
        return curve;
    }
}

