package com.ownProject.rigflow.editor.lib.kryo;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.io.IOException;
import java.io.OutputStream;

public final class KryoOutput extends OutputStream {
    private int maxCapacity;
    private int capacity;
    public int position;
    public int flushedTotal;
    private byte[] buffer;
    public OutputStream outputStream;

    public KryoOutput(int bufferSize, int maxBufferSize) {
        if (maxBufferSize < -1) {
            throw new IllegalArgumentException("maxBufferSize cannot be < -1: " + maxBufferSize);
        }
        this.capacity = bufferSize;
        this.maxCapacity = maxBufferSize == -1 ? Integer.MAX_VALUE : maxBufferSize;
        this.buffer = new byte[bufferSize];
    }

    public KryoOutput(OutputStream outputStream) {
        this(4096, 4096);
        if (outputStream == null) {
            throw new IllegalArgumentException("outputStream cannot be null.");
        }
        this.outputStream = outputStream;
    }

    public int total() {
        return this.flushedTotal + this.position;
    }

    private boolean require(int required) throws KryoException {
        if (this.capacity - this.position >= required) {
            return false;
        }
        if (required > this.maxCapacity) {
            throw new KryoException("Buffer overflow. Max capacity: " + this.maxCapacity + ", required: " + required);
        }
        this.flush();
        while (this.capacity - this.position < required) {
            if (this.capacity == this.maxCapacity) {
                throw new KryoException("Buffer overflow. Available: " + (this.capacity - this.position) + ", required: " + required);
            }
            this.capacity = Math.min(this.capacity << 1, this.maxCapacity);
            if (this.capacity < 0) {
                this.capacity = this.maxCapacity;
            }
            byte[] newBuffer = new byte[this.capacity];
            EditorGlobals.arrayCopy(this.buffer, 0, newBuffer, 0, this.position);
            this.buffer = newBuffer;
        }
        return true;
    }

    @Override
    public void flush() throws KryoException {
        if (this.outputStream == null) {
            return;
        }
        try {
            this.outputStream.write(this.buffer, 0, this.position);
        }
        catch (IOException e) {
            throw new KryoException(e);
        }
        this.flushedTotal += this.position;
        this.position = 0;
    }

    @Override
    public void close() throws KryoException {
        this.flush();
        if (this.outputStream != null) {
            try {
                this.outputStream.close();
            }
            catch (IOException ignored) {
                // closing is best effort
            }
        }
    }

    @Override
    public void write(int value) throws KryoException {
        if (this.position == this.capacity) {
            this.require(1);
        }
        this.buffer[this.position++] = (byte)value;
    }

    @Override
    public void write(byte[] bytes) throws KryoException {
        if (bytes == null) {
            throw new IllegalArgumentException("bytes cannot be null.");
        }
        this.writeByteRange(bytes, 0, bytes.length);
    }

    @Override
    public void write(byte[] bytes, int offset, int length) throws KryoException {
        this.writeByteRange(bytes, offset, length);
    }

    public void writeByte(byte value) throws KryoException {
        if (this.position == this.capacity) {
            this.require(1);
        }
        this.buffer[this.position++] = value;
    }

    public void writeLowByte(int value) throws KryoException {
        if (this.position == this.capacity) {
            this.require(1);
        }
        this.buffer[this.position++] = (byte)value;
    }

    public void writeBytes(byte[] bytes) throws KryoException {
        if (bytes == null) {
            throw new IllegalArgumentException("bytes cannot be null.");
        }
        this.writeByteRange(bytes, 0, bytes.length);
    }

    public void writeByteRange(byte[] bytes, int offset, int count) throws KryoException {
        if (bytes == null) {
            throw new IllegalArgumentException("bytes cannot be null.");
        }
        int copyCount = Math.min(this.capacity - this.position, count);
        while (true) {
            EditorGlobals.arrayCopy(bytes, offset, this.buffer, this.position, copyCount);
            this.position += copyCount;
            count -= copyCount;
            if (count == 0) {
                return;
            }
            offset += copyCount;
            copyCount = Math.min(this.capacity, count);
            this.require(copyCount);
        }
    }

    public void writeInt(int value) throws KryoException {
        this.require(4);
        byte[] bytes = this.buffer;
        this.buffer[this.position++] = (byte)(value >> 24);
        bytes[this.position++] = (byte)(value >> 16);
        bytes[this.position++] = (byte)(value >> 8);
        bytes[this.position++] = (byte)value;
    }

    public int writeVarInt(int value, boolean optimizePositive) throws KryoException {
        if (!optimizePositive) {
            value = value << 1 ^ value >> 31;
        }
        if (value >>> 7 == 0) {
            this.require(1);
            this.buffer[this.position++] = (byte)value;
            return 1;
        }
        if (value >>> 14 == 0) {
            this.require(2);
            this.buffer[this.position++] = (byte)(value & 0x7F | 0x80);
            this.buffer[this.position++] = (byte)(value >>> 7);
            return 2;
        }
        if (value >>> 21 == 0) {
            this.require(3);
            this.buffer[this.position++] = (byte)(value & 0x7F | 0x80);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80);
            this.buffer[this.position++] = (byte)(value >>> 14);
            return 3;
        }
        if (value >>> 28 == 0) {
            this.require(4);
            this.buffer[this.position++] = (byte)(value & 0x7F | 0x80);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80);
            this.buffer[this.position++] = (byte)(value >>> 14 | 0x80);
            this.buffer[this.position++] = (byte)(value >>> 21);
            return 4;
        }
        this.require(5);
        this.buffer[this.position++] = (byte)(value & 0x7F | 0x80);
        this.buffer[this.position++] = (byte)(value >>> 7 | 0x80);
        this.buffer[this.position++] = (byte)(value >>> 14 | 0x80);
        this.buffer[this.position++] = (byte)(value >>> 21 | 0x80);
        this.buffer[this.position++] = (byte)(value >>> 28);
        return 5;
    }

    public void writeString(String value) throws KryoException {
        if (value == null) {
            this.writeLowByte(128);
            return;
        }
        int charCount = value.length();
        if (charCount == 0) {
            this.writeLowByte(129);
            return;
        }
        boolean isAscii = false;
        int charIndex;
        if (charCount > 1 && charCount < 64) {
            isAscii = true;
            for (charIndex = 0; charIndex < charCount; ++charIndex) {
                char ch = value.charAt(charIndex);
                if (ch > '\u007f') {
                    isAscii = false;
                    break;
                }
            }
        }
        int charLimit;
        if (isAscii) {
            if (this.capacity - this.position < charCount) {
                charLimit = charCount;
                byte[] byteArray = this.buffer;
                charCount = 0;
                int chunkSize = Math.min(charLimit, this.capacity - this.position);
                while (charCount < charLimit) {
                    int chunkStart = charCount;
                    value.getBytes(chunkStart, chunkStart + chunkSize, byteArray, this.position);
                    this.position += chunkSize;
                    if (!this.require(chunkSize = Math.min(charLimit - (charCount += chunkSize), this.capacity))) continue;
                    byteArray = this.buffer;
                }
            } else {
                value.getBytes(0, charCount, this.buffer, this.position);
                this.position += charCount;
            }
            int lastIndex = this.position - 1;
            this.buffer[lastIndex] = (byte)(this.buffer[lastIndex] | 0x80);
        } else {
            charIndex = charCount + 1;
            if (charIndex >>> 6 == 0) {
                this.require(1);
                this.buffer[this.position++] = (byte)(charIndex | 0x80);
            } else if (charIndex >>> 13 == 0) {
                this.require(2);
                byte[] twoByteBuffer = this.buffer;
                this.buffer[this.position++] = (byte)(charIndex | 0x40 | 0x80);
                twoByteBuffer[this.position++] = (byte)(charIndex >>> 6);
            } else if (charIndex >>> 20 == 0) {
                this.require(3);
                byte[] threeByteBuffer = this.buffer;
                this.buffer[this.position++] = (byte)(charIndex | 0x40 | 0x80);
                threeByteBuffer[this.position++] = (byte)(charIndex >>> 6 | 0x80);
                threeByteBuffer[this.position++] = (byte)(charIndex >>> 13);
            } else if (charIndex >>> 27 == 0) {
                this.require(4);
                byte[] fourByteBuffer = this.buffer;
                this.buffer[this.position++] = (byte)(charIndex | 0x40 | 0x80);
                fourByteBuffer[this.position++] = (byte)(charIndex >>> 6 | 0x80);
                fourByteBuffer[this.position++] = (byte)(charIndex >>> 13 | 0x80);
                fourByteBuffer[this.position++] = (byte)(charIndex >>> 20);
            } else {
                this.require(5);
                byte[] fiveByteBuffer = this.buffer;
                this.buffer[this.position++] = (byte)(charIndex | 0x40 | 0x80);
                fiveByteBuffer[this.position++] = (byte)(charIndex >>> 6 | 0x80);
                fiveByteBuffer[this.position++] = (byte)(charIndex >>> 13 | 0x80);
                fiveByteBuffer[this.position++] = (byte)(charIndex >>> 20 | 0x80);
                fiveByteBuffer[this.position++] = (byte)(charIndex >>> 27);
            }
            if (this.capacity - this.position >= charCount) {
                byte[] asciiBuffer = this.buffer;
                int writePosition = this.position;
                char asciiChar;
                for (charIndex = 0; charIndex < charCount && (asciiChar = value.charAt(charIndex)) <= '\u007f'; ++charIndex) {
                    asciiBuffer[writePosition++] = (byte)asciiChar;
                }
                this.position = writePosition;
            }
            if (charIndex < charCount) {
                charLimit = charCount;
                for (int j = charIndex; j < charLimit; ++j) {
                    if (this.position == this.capacity) {
                        this.require(Math.min(this.capacity, charLimit - j));
                    }
                    char utfChar = value.charAt(j);
                    charCount = utfChar;
                    if (utfChar <= '\u007f') {
                        this.buffer[this.position++] = (byte)charCount;
                        continue;
                    }
                    if (charCount > 2047) {
                        this.buffer[this.position++] = (byte)(0xE0 | charCount >> 12 & 0xF);
                        this.require(2);
                        this.buffer[this.position++] = (byte)(0x80 | charCount >> 6 & 0x3F);
                        this.buffer[this.position++] = (byte)(0x80 | charCount & 0x3F);
                        continue;
                    }
                    this.buffer[this.position++] = (byte)(0xC0 | charCount >> 6 & 0x1F);
                    this.require(1);
                    this.buffer[this.position++] = (byte)(0x80 | charCount & 0x3F);
                }
            }
        }
    }

    public void writeFloat(float value) throws KryoException {
        this.writeInt(Float.floatToIntBits(value));
    }

    public void writeShort(int value) throws KryoException {
        this.require(2);
        this.buffer[this.position++] = (byte)(value >>> 8);
        this.buffer[this.position++] = (byte)value;
    }

    public int writeVarLong(long value, boolean optimizePositive) throws KryoException {
        if (!optimizePositive) {
            value = value << 1 ^ value >> 63;
        }
        if (value >>> 7 == 0L) {
            this.require(1);
            this.buffer[this.position++] = (byte)value;
            return 1;
        }
        if (value >>> 14 == 0L) {
            this.require(2);
            this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 7);
            return 2;
        }
        if (value >>> 21 == 0L) {
            this.require(3);
            this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 14);
            return 3;
        }
        if (value >>> 28 == 0L) {
            this.require(4);
            this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 14 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 21);
            return 4;
        }
        if (value >>> 35 == 0L) {
            this.require(5);
            this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 14 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 21 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 28);
            return 5;
        }
        if (value >>> 42 == 0L) {
            this.require(6);
            this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 14 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 21 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 28 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 35);
            return 6;
        }
        if (value >>> 49 == 0L) {
            this.require(7);
            this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 14 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 21 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 28 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 35 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 42);
            return 7;
        }
        if (value >>> 56 == 0L) {
            this.require(8);
            this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 7 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 14 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 21 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 28 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 35 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 42 | 0x80L);
            this.buffer[this.position++] = (byte)(value >>> 49);
            return 8;
        }
        this.require(9);
        this.buffer[this.position++] = (byte)(value & 0x7FL | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 7 | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 14 | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 21 | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 28 | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 35 | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 42 | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 49 | 0x80L);
        this.buffer[this.position++] = (byte)(value >>> 56);
        return 9;
    }

    public void writeBoolean(boolean value) throws KryoException {
        this.require(1);
        this.buffer[this.position++] = (byte)(value ? 1 : 0);
    }

    public void writeChar(char ch) throws KryoException {
        this.require(2);
        this.buffer[this.position++] = (byte)(ch >>> 8);
        this.buffer[this.position++] = (byte)ch;
    }

    public void writeDouble(double value) throws KryoException {
        long bits = Double.doubleToLongBits(value);
        this.require(8);
        byte[] bytes = this.buffer;
        this.buffer[this.position++] = (byte)(bits >>> 56);
        bytes[this.position++] = (byte)(bits >>> 48);
        bytes[this.position++] = (byte)(bits >>> 40);
        bytes[this.position++] = (byte)(bits >>> 32);
        bytes[this.position++] = (byte)(bits >>> 24);
        bytes[this.position++] = (byte)(bits >>> 16);
        bytes[this.position++] = (byte)(bits >>> 8);
        bytes[this.position++] = (byte)bits;
    }
}

