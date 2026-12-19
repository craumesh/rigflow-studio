package com.ownProject.rigflow.editor.runtime.constraint;

public enum TransformMode {
    normal,
    onlyTranslation,
    noRotationOrReflection,
    noScale,
    noScaleOrReflection;

    public static final TransformMode[] transformModeArray;

    private TransformMode() {
    }

    static {
        transformModeArray = TransformMode.values();
    }
}

