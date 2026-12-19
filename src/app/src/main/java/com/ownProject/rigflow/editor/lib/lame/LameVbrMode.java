package com.ownProject.rigflow.editor.lib.lame;

public final class LameVbrMode {
    public static final int VBR_OFF = 1;
    public static final int VBR_MT = 2;
    public static final int VBR_RH = 3;
    public static final int VBR_ABR = 4;
    public static final int VBR_MTRH = 5;
    private static final int[] VALUES = new int[]{VBR_OFF, VBR_MT, VBR_RH, VBR_ABR, VBR_MTRH};

    public static int[] values() {
        return VALUES.clone();
    }
}

