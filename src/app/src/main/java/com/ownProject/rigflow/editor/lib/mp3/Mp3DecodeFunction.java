package com.ownProject.rigflow.editor.lib.mp3;

interface Mp3DecodeFunction {
    int decode(Mp3MpglibState state, byte[] input, int inputPos, int inputSize, float[] output, int outputSize, Mp3ProcessedBytes processed);
}

