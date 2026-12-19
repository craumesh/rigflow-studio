package com.ownProject.rigflow.editor.lib.lame;

public final class LameShortBlockMode {
    public static final int ALLOWED = 1;
    public static final int COUPLED = 2;
    public static final int DISPENSED = 3;
    public static final int FORCED = 4;
    private static final int[] VALUES = new int[]{ALLOWED, COUPLED, DISPENSED, FORCED};

    public static int[] values() {
        return VALUES.clone();
    }
}

