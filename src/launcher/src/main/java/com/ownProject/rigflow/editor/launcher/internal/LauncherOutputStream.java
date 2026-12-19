package com.ownProject.rigflow.editor.launcher.internal;

import java.io.IOException;
import java.io.OutputStream;

public final class LauncherOutputStream
extends OutputStream {
    private OutputStream[] streams;

    public LauncherOutputStream(OutputStream ... streams) {
        if (streams == null) {
            throw new IllegalArgumentException("streams cannot be null.");
        }
        this.streams = streams;
    }

    @Override
    public final void write(int value) throws IOException {
        for (int i = 0; i < this.streams.length; ++i) {
            OutputStream outputStream = this.streams[i];
            synchronized (outputStream) {
                this.streams[i].write(value);
            }
        }
    }

    @Override
    public final void write(byte[] buffer, int offset, int length) throws IOException {
        for (int i = 0; i < this.streams.length; ++i) {
            OutputStream outputStream = this.streams[i];
            synchronized (outputStream) {
                this.streams[i].write(buffer, offset, length);
            }
        }
    }

    @Override
    public final void flush() throws IOException {
        for (int i = 0; i < this.streams.length; ++i) {
            OutputStream outputStream = this.streams[i];
            synchronized (outputStream) {
                this.streams[i].flush();
            }
        }
    }
}
