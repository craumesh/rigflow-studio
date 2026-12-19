package com.ownProject.rigflow.editor.runtime.constraint;

public enum SpacingMode {
    length,
    fixed,
    percent;

    public static final SpacingMode[] spacingModeArray;

    private SpacingMode() {
    }

    static {
        spacingModeArray = SpacingMode.values();
    }
}

