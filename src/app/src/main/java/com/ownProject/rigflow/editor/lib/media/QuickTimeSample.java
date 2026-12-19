package com.ownProject.rigflow.editor.lib.media;

public final class QuickTimeSample {
    long offset;
    long length;
    long duration;

    public QuickTimeSample(long sampleDuration, long sampleOffset, long sampleLength) {
        this.duration = sampleDuration;
        this.offset = sampleOffset;
        this.length = sampleLength;
    }
}

