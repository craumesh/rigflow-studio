package com.ownProject.rigflow.editor.lib.clipper;

public final class ClipperPolyFillType {
    public static final int EVEN_ODD = 1;
    public static final int NON_ZERO = 2;
    public static final int POSITIVE = 3;
    public static final int NEGATIVE = 4;
    private static final int[] VALUES = new int[]{EVEN_ODD, NON_ZERO, POSITIVE, NEGATIVE};

    public static int[] values() {
        return VALUES.clone();
    }
}

