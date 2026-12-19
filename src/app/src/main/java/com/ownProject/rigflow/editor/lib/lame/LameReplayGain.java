package com.ownProject.rigflow.editor.lib.lame;

public final class LameReplayGain {
    float[] leftInPreBuf = new float[20];
    int leftInPre;
    float[] leftStepBuf = new float[2411];
    int leftStep;
    float[] leftOutBuf = new float[2411];
    int leftOut;
    float[] rightInPreBuf = new float[20];
    int rightInPre;
    float[] rightStepBuf = new float[2411];
    int rightStep;
    float[] rightOutBuf = new float[2411];
    int rightOut;
    int sampleWindow;
    int totalSamples;
    double leftSum;
    double rightSum;
    int freqIndex;
    int[] trackHistogram = new int[12000];
    int[] albumHistogram = new int[12000];
}

