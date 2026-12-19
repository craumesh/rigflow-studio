package com.ownProject.rigflow.editor.lib.media;

public final class QuickTimeChunk extends QuickTimeChunkWriter {
    protected int sampleDescriptionId;

    public QuickTimeChunk(QuickTimeSample firstSample, QuickTimeSample lastSample, int sampleCount, int descriptionId) {
        super(firstSample, lastSample, sampleCount);
        this.sampleDescriptionId = descriptionId;
    }

    @Override
    public boolean maybeAddChunk(QuickTimeChunk chunk) {
        if (this.sampleDescriptionId == chunk.sampleDescriptionId && this.lastSample.offset + this.lastSample.length == chunk.firstSample.offset) {
            return super.maybeAddChunk(chunk);
        }
        return false;
    }

    public long getChunkOffset() {
        return this.firstSample.offset;
    }
}

