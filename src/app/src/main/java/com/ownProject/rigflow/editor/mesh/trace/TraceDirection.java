package com.ownProject.rigflow.editor.mesh.trace;

final class TraceDirection {
    public static final int LEFT = 1;
    public static final int DOWN = 2;
    public static final int RIGHT = 3;
    public static final int UP = 4;
    private static final int[] VALUES = new int[]{LEFT, DOWN, RIGHT, UP};

    public static int[] values() {
        return VALUES.clone();
    }
}

