package com.ownProject.rigflow.editor.files;

import java.io.IOException;
import java.io.OutputStream;

public final class CountingOutputStream extends OutputStream {
    public int count;
    private final OutputStream delegate;

    public CountingOutputStream(OutputStream outputStream) {
        this.delegate = outputStream;
    }

    @Override
    public void write(int byteValue) throws IOException {
        ++this.count;
        if (this.delegate != null) {
            this.delegate.write(byteValue);
        }
    }

    @Override
    public void write(byte[] bytes) throws IOException {
        this.count += bytes.length;
        if (this.delegate != null) {
            this.delegate.write(bytes, 0, bytes.length);
        }
    }

    @Override
    public void write(byte[] bytes, int offset, int length) throws IOException {
        this.count += length;
        if (this.delegate != null) {
            this.delegate.write(bytes, offset, length);
        }
    }

    @Override
    public void flush() throws IOException {
        if (this.delegate != null) {
            this.delegate.flush();
        }
    }

    @Override
    public void close() throws IOException {
        if (this.delegate != null) {
            this.delegate.close();
        }
    }
}

