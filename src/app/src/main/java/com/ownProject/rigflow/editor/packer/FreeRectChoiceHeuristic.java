package com.ownProject.rigflow.editor.packer;

public final class FreeRectChoiceHeuristic {
    public static final int BEST_SHORT_SIDE_FIT = 1;
    public static final int BEST_LONG_SIDE_FIT = 2;
    public static final int BEST_AREA_FIT = 3;
    public static final int BOTTOM_LEFT_RULE = 4;
    public static final int CONTACT_POINT_RULE = 5;
    private static final int[] VALUES = new int[]{BEST_SHORT_SIDE_FIT, BEST_LONG_SIDE_FIT, BEST_AREA_FIT, BOTTOM_LEFT_RULE, CONTACT_POINT_RULE};

    public static int[] values() {
        return VALUES.clone();
    }
}

