package com.ownProject.rigflow.editor.lib.mp3;

final class Mp3DefaultSynthFunction implements Mp3SynthFunction {
    private Mp3MpglibInterface mpglibInterface;

    Mp3DefaultSynthFunction(Mp3MpglibInterface mpgInterface) {
        this.mpglibInterface = mpgInterface;
    }

    @Override
    public int synthMono(Mp3MpglibState state, float[] input, int inputPos, float[] output, Mp3ProcessedBytes processed) {
        return this.mpglibInterface.synth.synth1to1Mono(state, input, inputPos, output, processed);
    }

    @Override
    public int synth(Mp3MpglibState state, float[] input, int inputPos, int channel, float[] output, Mp3ProcessedBytes processed) {
        return this.mpglibInterface.synth.synth1to1(state, input, inputPos, channel, output, processed);
    }
}

