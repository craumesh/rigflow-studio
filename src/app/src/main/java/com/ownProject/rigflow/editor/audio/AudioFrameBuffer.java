package com.ownProject.rigflow.editor.audio;

public final class AudioFrameBuffer {
    public static final int UNKNOWN = 1;
    public static final int RAW = 2;
    public static final int WAVE = 3;
    public static final int AIFF = 4;
    public static final int MP1 = 5;
    public static final int MP2 = 6;
    public static final int MP3 = 7;
    public static final int MP123 = 8;
    public static final int OGG = 9;
    private static final int[] VALUES = new int[]{UNKNOWN, RAW, WAVE, AIFF, MP1, MP2, MP3, MP123, OGG};

    public static int[] values() {
        return VALUES.clone();
    }
}

