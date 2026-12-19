package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.nio.ByteOrder;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.ImageOutputStreamImpl;

public final class AviChunkOutputStream extends ImageOutputStreamImpl {
    private ImageOutputStream out;
    private long streamOffset;
    private long writtenLength;
    private boolean forwardFlush;

    public AviChunkOutputStream(ImageOutputStream imageOutputStream, ByteOrder byteOrder, boolean shouldForwardFlush) throws IOException {
        this(imageOutputStream, imageOutputStream.getStreamPosition(), byteOrder, shouldForwardFlush);
    }

    private AviChunkOutputStream(ImageOutputStream imageOutputStream, long offset, ByteOrder byteOrder, boolean shouldForwardFlush) throws IOException {
        this.out = imageOutputStream;
        this.streamOffset = offset;
        this.forwardFlush = shouldForwardFlush;
        this.setByteOrder(byteOrder);
        imageOutputStream.seek(offset);
    }

    private long available() throws IOException {
        this.checkClosed();
        long position = this.out.getStreamPosition();
        if (position < this.streamOffset) {
            this.out.seek(this.streamOffset);
            position = this.streamOffset;
        }
        return this.streamOffset + this.out.length() - position;
    }

    @Override
    public int read() throws IOException {
        if (this.available() <= 0L) {
            return -1;
        }
        return this.out.read();
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        long remaining = this.available();
        if (remaining <= 0L) {
            return -1;
        }
        int bytesRead = this.out.read(buffer, offset, (int)Math.min(length, remaining));
        return bytesRead;
    }

    @Override
    public long getStreamPosition() throws IOException {
        return this.out.getStreamPosition() - this.streamOffset;
    }

    @Override
    public void seek(long position) throws IOException {
        this.out.seek(position + this.streamOffset);
        this.writtenLength = Math.max(position - this.streamOffset + 1L, this.writtenLength);
    }

    @Override
    public void flush() throws IOException {
        if (this.forwardFlush) {
            this.out.flush();
        }
    }

    @Override
    public long getFlushedPosition() {
        return this.out.getFlushedPosition() - this.streamOffset;
    }

    @Override
    public boolean isCached() {
        return this.out.isCached();
    }

    @Override
    public boolean isCachedMemory() {
        return this.out.isCachedMemory();
    }

    @Override
    public boolean isCachedFile() {
        return this.out.isCachedFile();
    }

    @Override
    public long length() {
        return this.writtenLength;
    }

    @Override
    public void write(int value) throws IOException {
        this.out.write(value);
        this.writtenLength = Math.max(this.out.getStreamPosition() - this.streamOffset, this.writtenLength);
    }

    @Override
    public void write(byte[] buffer, int offset, int length) throws IOException {
        this.out.write(buffer, offset, length);
        this.writtenLength = Math.max(this.out.getStreamPosition() - this.streamOffset, this.writtenLength);
    }
}

