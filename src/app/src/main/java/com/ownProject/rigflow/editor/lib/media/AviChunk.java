package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;

public abstract class AviChunk {
    protected String chunkType;
    protected long offset;

    public AviChunk(AbstractAviStream aviStream, String type) throws IOException {
        this.chunkType = type;
        this.offset = aviStream.getRelativeStreamPosition();
    }

    public abstract void finish() throws IOException;

    public abstract long size();
}

