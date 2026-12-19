package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteOrder;
import java.util.Arrays;
import javax.imageio.stream.ImageOutputStreamImpl;

public final class ByteArrayImageOutputStream extends ImageOutputStreamImpl {
    private byte[] buffer;
    private int count;
    private final int arrayOffset;

    public ByteArrayImageOutputStream(int initialCapacity) {
        this(new byte[initialCapacity]);
    }

    public ByteArrayImageOutputStream(byte[] buf) {
        this(buf, ByteOrder.BIG_ENDIAN);
    }

    private ByteArrayImageOutputStream(byte[] buf, ByteOrder byteOrder) {
        this(buf, 0, buf.length, byteOrder);
    }

    private ByteArrayImageOutputStream(byte[] buf, int offset, int length, ByteOrder byteOrder) {
        this.buffer = buf;
        this.streamPos = offset;
        this.count = Math.min(offset + length, buf.length);
        this.arrayOffset = offset;
        this.byteOrder = byteOrder;
    }

    public ByteArrayImageOutputStream(ByteOrder byteOrder) {
        this(new byte[16], byteOrder);
    }

    @Override
    public synchronized int read() throws IOException {
        this.flushBits();
        return this.streamPos < this.count ? this.buffer[(int)this.streamPos++] & 0xFF : -1;
    }

    @Override
    public synchronized int read(byte[] dest, int offset, int length) throws IOException {
        this.flushBits();
        if (dest == null) {
            throw new NullPointerException();
        }
        if (offset < 0 || length < 0 || length > dest.length - offset) {
            throw new IndexOutOfBoundsException();
        }
        if (this.streamPos >= this.count) {
            return -1;
        }
        if (this.streamPos + length > this.count) {
            length = (int)(this.count - this.streamPos);
        }
        if (length <= 0) {
            return 0;
        }
        EditorGlobals.arrayCopy(this.buffer, (int)this.streamPos, dest, offset, length);
        this.streamPos += (long)length;
        return length;
    }

    @Override
    public void close() {
    }

    @Override
    public long getStreamPosition() throws IOException {
        this.checkClosed();
        return this.streamPos - this.arrayOffset;
    }

    @Override
    public void seek(long pos) throws IOException {
        this.checkClosed();
        this.flushBits();
        if (pos < this.flushedPos) {
            throw new IndexOutOfBoundsException("pos < flushedPos!");
        }
        this.streamPos = pos + this.arrayOffset;
    }

    @Override
    public synchronized void write(int byteValue) throws IOException {
        this.flushBits();
        long newCount = Math.max(this.streamPos + 1L, this.count);
        if (newCount > Integer.MAX_VALUE) {
            throw new IndexOutOfBoundsException(newCount + " > max array size");
        }
        if (newCount > this.buffer.length) {
            this.buffer = Arrays.copyOf(this.buffer, Math.max(this.buffer.length << 1, (int)newCount));
        }
        this.buffer[(int)this.streamPos++] = (byte)byteValue;
        this.count = (int)newCount;
    }

    @Override
    public synchronized void write(byte[] src) throws IOException {
        this.write(src, 0, src.length);
    }

    @Override
    public synchronized void write(byte[] src, int offset, int length) throws IOException {
        this.flushBits();
        if (offset < 0 || offset > src.length || length < 0 || offset + length > src.length || offset + length < 0) {
            throw new IndexOutOfBoundsException("off=" + offset + ", len=" + length + ", b.length=" + src.length);
        }
        if (length == 0) {
            return;
        }
        int newCount = Math.max((int)this.streamPos + length, this.count);
        if (newCount > this.buffer.length) {
            this.buffer = Arrays.copyOf(this.buffer, Math.max(this.buffer.length << 1, newCount));
        }
        EditorGlobals.arrayCopy(src, offset, this.buffer, (int)this.streamPos, length);
        this.streamPos += (long)length;
        this.count = newCount;
    }

    public void toOutputStream(OutputStream out) throws IOException {
        out.write(this.buffer, this.arrayOffset, this.count);
    }

    public synchronized byte[] toByteArray() {
        byte[] result = new byte[this.count - this.arrayOffset];
        EditorGlobals.arrayCopy(this.buffer, this.arrayOffset, result, 0, this.count);
        return result;
    }

    public byte[] getBuffer() {
        return this.buffer;
    }

    @Override
    public long length() {
        return this.count - this.arrayOffset;
    }

    public synchronized void clear() {
        this.count = this.arrayOffset;
        this.streamPos = this.arrayOffset;
    }
}

