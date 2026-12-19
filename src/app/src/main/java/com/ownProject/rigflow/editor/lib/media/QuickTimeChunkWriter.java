package com.ownProject.rigflow.editor.lib.media;

public abstract class QuickTimeChunkWriter {
    protected QuickTimeSample firstSample;
    protected QuickTimeSample lastSample;
    protected long sampleCount;

    protected QuickTimeChunkWriter(QuickTimeSample first, QuickTimeSample last, long count) {
        this.firstSample = first;
        this.lastSample = last;
        this.sampleCount = count;
        if (count > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Capacity exceeded");
        }
    }

    protected QuickTimeChunkWriter(QuickTimeChunkWriter group) {
        this.firstSample = group.firstSample;
        this.lastSample = group.lastSample;
        this.sampleCount = group.sampleCount;
    }

    protected boolean maybeAddChunk(QuickTimeChunk chunk) {
        if (this.sampleCount + chunk.sampleCount <= Integer.MAX_VALUE) {
            this.lastSample = chunk.lastSample;
            this.sampleCount += chunk.sampleCount;
            return true;
        }
        return false;
    }

    public final long getSampleCount() {
        return this.sampleCount;
    }
}

