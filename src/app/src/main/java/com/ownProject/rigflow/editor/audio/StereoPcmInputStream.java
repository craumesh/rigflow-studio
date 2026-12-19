package com.ownProject.rigflow.editor.audio;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

public final class StereoPcmInputStream extends InputStream {
    private final ByteBuffer leftBuffer;
    private final ByteBuffer[] interleavedBuffers;
    private int byteIndex;

    public StereoPcmInputStream(ByteBuffer left, ByteBuffer right) {
        if (left.remaining() != right.remaining()) {
            throw new IllegalArgumentException();
        }
        this.leftBuffer = left;
        this.interleavedBuffers = new ByteBuffer[]{left, left, right, right};
    }

    @Override
    public int read() throws IOException {
        ByteBuffer buffer = this.interleavedBuffers[this.byteIndex++ % 4];
        if (!buffer.hasRemaining()) {
            return -1;
        }
        return buffer.get() & 0xFF;
    }

    @Override
    public int read(byte[] dest, int offset, int length) throws IOException {
        ByteBuffer[] buffers = this.interleavedBuffers;
        if (this.byteIndex % 4 != 0) {
            throw new IllegalStateException();
        }
        if (length == 0) {
            return 0;
        }
        length = Math.min(this.leftBuffer.remaining() << 1, length);
        if (length == 0) {
            return -1;
        }
        this.byteIndex = this.readInterleaved(dest, buffers, this.byteIndex, length);
        return length;
    }

    private int readInterleaved(byte[] dest, ByteBuffer[] buffers, int position, int length) {
        for (int j = 0; j < length; ++j) {
            dest[j] = buffers[position++ % 4].get();
        }
        return position;
    }

    @Override
    public int available() throws IOException {
        return this.leftBuffer.remaining() << 1;
    }
}

