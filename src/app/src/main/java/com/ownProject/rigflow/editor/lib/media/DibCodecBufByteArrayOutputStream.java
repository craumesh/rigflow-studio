package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

public final class DibCodecBufByteArrayOutputStream extends ByteArrayOutputStream {
    public int position;

    public DibCodecBufByteArrayOutputStream(int initialSize) {
        if (initialSize < 0) {
            throw new IllegalArgumentException("Negative initial size: " + initialSize);
        }
        this.buf = new byte[initialSize];
    }

    public DibCodecBufByteArrayOutputStream(byte[] buffer) {
        this.buf = buffer;
    }

    @Override
    public synchronized void write(int value) {
        int newCount = Math.max(this.position + 1, this.count);
        if (newCount > this.buf.length) {
            this.buf = Arrays.copyOf(this.buf, Math.max(this.buf.length << 1, newCount));
        }
        this.buf[this.position++] = (byte)value;
        this.count = newCount;
    }

    @Override
    public synchronized void write(byte[] bytes, int offset, int length) {
        if (offset < 0 || offset > bytes.length || length < 0 || offset + length > bytes.length || offset + length < 0) {
            throw new IndexOutOfBoundsException();
        }
        if (length == 0) {
            return;
        }
        int newCount = Math.max(this.position + length, this.count);
        if (newCount > this.buf.length) {
            this.buf = Arrays.copyOf(this.buf, Math.max(this.buf.length << 1, newCount));
        }
        EditorGlobals.arrayCopy(bytes, offset, this.buf, this.position, length);
        this.position += length;
        this.count = newCount;
    }

    @Override
    public synchronized void reset() {
        this.count = 0;
        this.position = 0;
    }

    public byte[] getBuf() {
        return this.buf;
    }
}

