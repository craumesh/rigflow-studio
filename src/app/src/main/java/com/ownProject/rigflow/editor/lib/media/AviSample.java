package com.ownProject.rigflow.editor.lib.media;

public final class AviSample {
    String chunkType;
    long offset;
    long length;
    int duration;
    boolean isKeyframe;
    long timeStamp;

    public AviSample(String chunkType, int sampleDuration, long chunkOffset, long chunkLength, boolean isKeyframe) {
        this.chunkType = chunkType;
        this.duration = sampleDuration;
        this.offset = chunkOffset;
        this.length = chunkLength;
        this.isKeyframe = isKeyframe;
    }
}

