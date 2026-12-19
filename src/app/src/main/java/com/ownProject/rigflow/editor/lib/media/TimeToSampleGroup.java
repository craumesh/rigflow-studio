package com.ownProject.rigflow.editor.lib.media;

public final class TimeToSampleGroup extends QuickTimeChunkWriter {
    public TimeToSampleGroup(QuickTimeChunkWriter group) {
        super(group);
    }

    @Override
    public boolean maybeAddChunk(QuickTimeChunk chunk) {
        if (this.firstSample.duration == chunk.firstSample.duration) {
            return super.maybeAddChunk(chunk);
        }
        return false;
    }

    public long getSampleDuration() {
        return this.firstSample.duration;
    }
}

