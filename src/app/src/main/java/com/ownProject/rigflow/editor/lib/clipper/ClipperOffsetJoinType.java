package com.ownProject.rigflow.editor.lib.clipper;

public final class ClipperOffsetJoinType {
    public static final int SQUARE = 1;
    public static final int ROUND = 2;
    public static final int MITER = 3;
    private static final int[] VALUES = new int[]{SQUARE, ROUND, MITER};

    public static int[] values() {
        return VALUES.clone();
    }
}

