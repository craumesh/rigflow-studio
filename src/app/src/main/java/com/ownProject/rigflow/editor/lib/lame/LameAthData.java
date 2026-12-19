package com.ownProject.rigflow.editor.lib.lame;

public final class LameAthData {
    int useAdjust;
    float aaSensitivityP;
    float adjust;
    float adjustLimit;
    float decay;
    float floor;
    float[] longSfb = new float[22];
    float[] shortSfb = new float[13];
    float[] psfb21 = new float[6];
    float[] psfb12 = new float[6];
    float[] cbLong = new float[64];
    float[] cbShort = new float[64];
    float[] eqlWeight = new float[512];
}

