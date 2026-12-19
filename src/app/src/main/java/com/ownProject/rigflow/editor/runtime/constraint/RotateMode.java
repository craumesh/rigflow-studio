package com.ownProject.rigflow.editor.runtime.constraint;

public enum RotateMode {
    tangent,
    chain,
    chainScale;

    public static final RotateMode[] rotateModeArray;

    private RotateMode() {
    }

    static {
        rotateModeArray = RotateMode.values();
    }
}

