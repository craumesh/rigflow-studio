package com.ownProject.rigflow.editor.lib.mp3;

interface Mp3SynthFunction {
    int synthMono(Mp3MpglibState state, float[] input, int inputPos, float[] output, Mp3ProcessedBytes processed);

    int synth(Mp3MpglibState state, float[] input, int inputPos, int channel, float[] output, Mp3ProcessedBytes processed);
}

