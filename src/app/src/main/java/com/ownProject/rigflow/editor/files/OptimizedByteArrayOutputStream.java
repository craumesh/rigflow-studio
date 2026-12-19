package com.ownProject.rigflow.editor.files;

import java.io.ByteArrayOutputStream;

public final class OptimizedByteArrayOutputStream extends ByteArrayOutputStream {
    public OptimizedByteArrayOutputStream(int size) {
        super(size);
    }

    @Override
    public synchronized byte[] toByteArray() {
        if (this.count == this.buf.length) {
            return this.buf;
        }
        return super.toByteArray();
    }

    public byte[] getBuf() {
        return this.buf;
    }
}

