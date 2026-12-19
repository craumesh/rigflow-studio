package com.ownProject.rigflow.editor.lib.vorbis;

final class VorbisRealFft {
    int size;
    float[] trigCache;
    int[] splitCache;
    static int[] tryFactors = new int[]{4, 2, 3, 5};
    static float twoPi = (float)Math.PI * 2;
}

