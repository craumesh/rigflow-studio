package com.ownProject.rigflow.editor.mesh.weights;

public enum WeightEditMode {
    direct,
    add,
    remove,
    replace;

    public static final WeightEditMode[] VALUES;

    private WeightEditMode() {
    }

    static {
        VALUES = WeightEditMode.values();
    }
}

