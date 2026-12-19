package com.ownProject.rigflow.editor.lib.media;

public final class AiffHeader {
    public short numChannels;
    public int numSampleFrames;
    public short sampleSize;
    public double sampleRate;
    public int sampleType;
    public AiffSoundDataChunk blockAlign = new AiffSoundDataChunk();
}

