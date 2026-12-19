package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;

public interface MovieWriter {
    int addTrack(MediaFormat mediaFormat) throws IOException;

    MediaFormat getFormat(int track);

    void write(int track, MediaBuffer buffer) throws IOException;

    void close() throws IOException;
}

