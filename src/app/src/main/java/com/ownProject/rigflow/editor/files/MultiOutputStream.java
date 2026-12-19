package com.ownProject.rigflow.editor.files;

import java.io.IOException;
import java.io.OutputStream;

public final class MultiOutputStream extends OutputStream {
    private final OutputStream[] streams;

    public MultiOutputStream(OutputStream ... outputStreams) {
        if (outputStreams == null) {
            throw new IllegalArgumentException("streams cannot be null.");
        }
        this.streams = outputStreams;
    }

    @Override
    public void write(int byteValue) throws IOException {
        for (int j = 0; j < this.streams.length; ++j) {
            OutputStream stream = this.streams[j];
            synchronized (stream) {
                this.streams[j].write(byteValue);
            }
        }
    }

    @Override
    public void write(byte[] bytes, int offset, int length) throws IOException {
        for (int j = 0; j < this.streams.length; ++j) {
            OutputStream stream = this.streams[j];
            synchronized (stream) {
                this.streams[j].write(bytes, offset, length);
            }
        }
    }
}

