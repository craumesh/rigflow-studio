package com.ownProject.rigflow.editor.properties.slot;

public final class SlotIconState {
    public static final int NORMAL = 1;
    public static final int ORDER_UP = 2;
    public static final int ORDER_DOWN = 3;
    private static final int[] VALUES = new int[]{NORMAL, ORDER_UP, ORDER_DOWN};

    public static int[] values() {
        return VALUES.clone();
    }
}

