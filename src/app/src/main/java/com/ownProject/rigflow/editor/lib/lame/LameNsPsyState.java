package com.ownProject.rigflow.editor.lib.lame;

public final class LameNsPsyState {
    float[][] lastEnSubshort = new float[4][9];
    int[] lastAttacks = new int[4];
    float[] peFirBuf = new float[19];
    float[] longFact = new float[22];
    float[] shortFact = new float[13];
    float attackThreshold;
    float attackThresholdShort;
}

