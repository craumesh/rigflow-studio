package com.ownProject.rigflow.editor.lib.media;

public final class SampleSizeGroup extends QuickTimeChunkWriter {
    public SampleSizeGroup(QuickTimeChunkWriter group) {
        super(group);
    }

    @Override
    public boolean maybeAddChunk(QuickTimeChunk chunk) {
        if (this.firstSample.length == chunk.firstSample.length) {
            return super.maybeAddChunk(chunk);
        }
        return false;
    }

    public long getSampleLength() {
        return this.firstSample.length;
    }
}

