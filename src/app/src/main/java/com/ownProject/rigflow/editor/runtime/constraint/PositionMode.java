package com.ownProject.rigflow.editor.runtime.constraint;

public enum PositionMode {
    fixed,
    percent;

    public static final PositionMode[] positionModeArray;

    private PositionMode() {
    }

    static {
        positionModeArray = PositionMode.values();
    }
}

