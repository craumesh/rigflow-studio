package com.ownProject.rigflow.editor.lib.mp3;

final class Mp3GranuleChannelInfo {
    int scfsi;
    int part23Length;
    int bigValues;
    int scalefacCompress;
    int blockType;
    int mixedBlockFlag;
    int[] tableSelect = new int[3];
    int[] maxBand = new int[3];
    int maxBandLong;
    int maxB;
    int region1Start;
    int region2Start;
    int preFlag;
    int scalefacScale;
    int count1TableSelect;
    float[][] fullGain = new float[3][];
    int[] fullGainPos = new int[3];
    float[] pow2Gain;
    int pow2GainPos;
}

