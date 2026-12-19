package com.ownProject.rigflow.editor.files;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

public final class ByteBufferInputStream extends InputStream {
    private ByteBuffer buffer;

    public ByteBufferInputStream(ByteBuffer byteBuffer) {
        this.buffer = byteBuffer;
    }

    @Override
    public int read() throws IOException {
        if (!this.buffer.hasRemaining()) {
            return -1;
        }
        return this.buffer.get() & 0xFF;
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws IOException {
        if (length == 0) {
            return 0;
        }
        length = Math.min(this.buffer.remaining(), length);
        if (length == 0) {
            return -1;
        }
        this.buffer.get(bytes, offset, length);
        return length;
    }

    @Override
    public int available() throws IOException {
        return this.buffer.remaining();
    }
}

