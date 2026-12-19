package com.ownProject.rigflow.editor.geometry;

public final class EdgeLineThickness {
    public static final int THIN = 1;
    public static final int NORMAL = 2;
    public static final int THICK = 3;
    public static final int MEDIUM_THICK = 4;
    public static final int SOLID_THICK = 5;
    private static final int[] VALUES = new int[]{THIN, NORMAL, THICK, MEDIUM_THICK, SOLID_THICK};

    public static int[] values() {
        return VALUES.clone();
    }
}

