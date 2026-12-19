package com.ownProject.rigflow.editor.lib.clipper;

public final class ClipperJoinType {
    public static final int INTERSECTION = 1;
    public static final int UNION = 2;
    public static final int DIFFERENCE = 3;
    public static final int XOR = 4;
    private static final int[] VALUES = new int[]{INTERSECTION, UNION, DIFFERENCE, XOR};

    public static int[] values() {
        return VALUES.clone();
    }
}

