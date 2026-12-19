package com.ownProject.rigflow.editor.lib.kryo;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.io.IOException;
import java.io.InputStream;

public class KryoInput extends InputStream {
    public byte[] buffer;
    public int capacity;
    public int position;
    public int limit;
    public int total;
    private char[] chars = new char[32];
    public InputStream inputStream;

    public KryoInput(int bufferSize) {
        this.capacity = bufferSize;
        this.buffer = new byte[bufferSize];
    }

    private int fill(byte[] bytes, int offset, int length) throws KryoException {
        if (this.inputStream == null) {
            return -1;
        }
        try {
            return this.inputStream.read(bytes, offset, length);
        }
        catch (IOException e) {
            throw new KryoException(e);
        }
    }

    public int require(int required) throws KryoException {
        int remaining = this.limit - this.position;
        if (remaining >= required) {
            return remaining;
        }
        if (required > this.capacity) {
            throw new KryoException("Buffer too small: capacity: " + this.capacity + ", required: " + required);
        }
        int count = this.fill(this.buffer, this.limit, this.capacity - this.limit);
        if (count == -1) {
            throw new KryoException("Buffer underflow.");
        }
        if ((remaining += count) >= required) {
            this.limit += count;
            return remaining;
        }
        EditorGlobals.arrayCopy(this.buffer, this.position, this.buffer, 0, remaining);
        this.total += this.position;
        this.position = 0;
        do {
            count = this.fill(this.buffer, remaining, this.capacity - remaining);
            if (count != -1) continue;
            if (remaining >= required) break;
            throw new KryoException("Buffer underflow.");
        } while ((remaining += count) < required);
        this.limit = remaining;
        return remaining;
    }

    private int optional(int requested) throws KryoException {
        int remaining = this.limit - this.position;
        if (remaining >= requested) {
            return requested;
        }
        requested = Math.min(requested, this.capacity);
        int count = this.fill(this.buffer, this.limit, this.capacity - this.limit);
        if (count == -1) {
            return remaining == 0 ? -1 : Math.min(remaining, requested);
        }
        remaining += count;
        if (remaining >= requested) {
            this.limit += count;
            return requested;
        }
        EditorGlobals.arrayCopy(this.buffer, this.position, this.buffer, 0, remaining);
        this.total += this.position;
        this.position = 0;
        while (true) {
            count = this.fill(this.buffer, remaining, this.capacity - remaining);
            if (count == -1) break;
            remaining += count;
            if (remaining >= requested) break;
        }
        this.limit = remaining;
        return remaining == 0 ? -1 : Math.min(remaining, requested);
    }

    @Override
    public int available() throws IOException {
        return this.limit - this.position + (null != this.inputStream ? this.inputStream.available() : 0);
    }

    @Override
    public int read() throws KryoException {
        if (this.optional(1) == 0) {
            return -1;
        }
        return this.buffer[this.position++] & 0xFF;
    }

    @Override
    public int read(byte[] bytes) throws KryoException {
        return this.read(bytes, 0, bytes.length);
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws KryoException {
        if (bytes == null) {
            throw new IllegalArgumentException("bytes cannot be null.");
        }
        int startingCount = length;
        int count = Math.min(this.limit - this.position, length);
        do {
            EditorGlobals.arrayCopy(this.buffer, this.position, bytes, offset, count);
            this.position += count;
            length -= count;
            if (length == 0) break;
            offset += count;
            count = this.optional(length);
            if (count == -1) {
                if (startingCount == length) {
                    return -1;
                }
                break;
            }
        } while (this.position != this.limit);
        return startingCount - length;
    }

    @Override
    public long skip(long count) throws KryoException {
        int chunkSize;
        for (long j = count; j > 0L; j -= (long)chunkSize) {
            chunkSize = Math.max(Integer.MAX_VALUE, (int)j);
            int remainingInChunk = chunkSize;
            int skipCount = Math.min(this.limit - this.position, remainingInChunk);
            while (true) {
                this.position += skipCount;
                remainingInChunk -= skipCount;
                if (remainingInChunk == 0) break;
                skipCount = Math.min(remainingInChunk, this.capacity);
                this.require(skipCount);
            }
        }
        return count;
    }

    @Override
    public void close() throws KryoException {
        if (this.inputStream != null) {
            try {
                this.inputStream.close();
            }
            catch (IOException ignored) {
                // closing is best effort
            }
        }
    }

    public final byte readByte() throws KryoException {
        this.require(1);
        return this.buffer[this.position++];
    }

    public final int readByteUnsigned() throws KryoException {
        this.require(1);
        return this.buffer[this.position++] & 0xFF;
    }

    public final int readInt() throws KryoException {
        this.require(4);
        byte[] bytes = this.buffer;
        int start = this.position;
        this.position = start + 4;
        return (bytes[start] & 0xFF) << 24 | (bytes[start + 1] & 0xFF) << 16 | (bytes[start + 2] & 0xFF) << 8 | bytes[start + 3] & 0xFF;
    }

    public final int readVarInt(boolean optimizePositive) throws KryoException {
        if (this.require(1) < 5) {
            return this.readVarIntSlow(optimizePositive);
        }
        byte b = this.buffer[this.position++];
        int result = b & 0x7F;
        if ((b & 0x80) != 0) {
            byte[] bytes = this.buffer;
            b = this.buffer[this.position++];
            result |= (b & 0x7F) << 7;
            if ((b & 0x80) != 0) {
                b = bytes[this.position++];
                result |= (b & 0x7F) << 14;
                if ((b & 0x80) != 0) {
                    b = bytes[this.position++];
                    result |= (b & 0x7F) << 21;
                    if ((b & 0x80) != 0) {
                        b = bytes[this.position++];
                        result |= (b & 0x7F) << 28;
                    }
                }
            }
        }
        return optimizePositive ? result : result >>> 1 ^ -(result & 1);
    }

    private int readVarIntSlow(boolean optimizePositive) {
        byte b = this.buffer[this.position++];
        int result = b & 0x7F;
        if ((b & 0x80) != 0) {
            this.require(1);
            byte[] bytes = this.buffer;
            b = this.buffer[this.position++];
            result |= (b & 0x7F) << 7;
            if ((b & 0x80) != 0) {
                this.require(1);
                b = bytes[this.position++];
                result |= (b & 0x7F) << 14;
                if ((b & 0x80) != 0) {
                    this.require(1);
                    b = bytes[this.position++];
                    result |= (b & 0x7F) << 21;
                    if ((b & 0x80) != 0) {
                        this.require(1);
                        b = bytes[this.position++];
                        result |= (b & 0x7F) << 28;
                    }
                }
            }
        }
        return optimizePositive ? result : result >>> 1 ^ -(result & 1);
    }

    public final String readString() {
        int charCount = this.require(1);
        byte b = this.buffer[this.position++];
        if ((b & 0x80) == 0) {
            return this.readAscii();
        }
        charCount = charCount >= 5 ? this.readUtf8Length(b) : this.readUtf8LengthSlow(b);
        switch (charCount) {
            case 0:
                return null;
            case 1:
                return "";
        }
        if (this.chars.length < --charCount) {
            this.chars = new char[charCount];
        }
        this.readUtf8(charCount);
        return new String(this.chars, 0, charCount);
    }

    private int readUtf8Length(int b) {
        int result = b & 0x3F;
        if ((b & 0x40) != 0) {
            byte[] bytes = this.buffer;
            b = this.buffer[this.position++];
            result |= (b & 0x7F) << 6;
            if ((b & 0x80) != 0) {
                b = bytes[this.position++];
                result |= (b & 0x7F) << 13;
                if ((b & 0x80) != 0) {
                    b = bytes[this.position++];
                    result |= (b & 0x7F) << 20;
                    if ((b & 0x80) != 0) {
                        b = bytes[this.position++];
                        result |= (b & 0x7F) << 27;
                    }
                }
            }
        }
        return result;
    }

    private int readUtf8LengthSlow(int b) {
        int result = b & 0x3F;
        if ((b & 0x40) != 0) {
            this.require(1);
            byte[] bytes = this.buffer;
            b = this.buffer[this.position++];
            result |= (b & 0x7F) << 6;
            if ((b & 0x80) != 0) {
                this.require(1);
                b = bytes[this.position++];
                result |= (b & 0x7F) << 13;
                if ((b & 0x80) != 0) {
                    this.require(1);
                    b = bytes[this.position++];
                    result |= (b & 0x7F) << 20;
                    if ((b & 0x80) != 0) {
                        this.require(1);
                        b = bytes[this.position++];
                        result |= (b & 0x7F) << 27;
                    }
                }
            }
        }
        return result;
    }

    private void readUtf8(int charCount) {
        byte[] bytes = this.buffer;
        char[] charArray = this.chars;
        int charIndex = 0;
        int count = Math.min(this.require(1), charCount);
        int bytePosition = this.position;
        while (charIndex < count) {
            byte b = bytes[bytePosition++];
            if (b < 0) {
                --bytePosition;
                break;
            }
            charArray[charIndex++] = (char)b;
        }
        this.position = bytePosition;
        if (charIndex < charCount) {
            this.readUtf8Slow(charCount, charIndex);
        }
    }

    private void readUtf8Slow(int charCount, int charIndex) {
        char[] charArray = this.chars;
        byte[] bytes = this.buffer;
        while (charIndex < charCount) {
            if (this.position == this.limit) {
                this.require(1);
            }
            int b = bytes[this.position++] & 0xFF;
            switch (b >> 4) {
                case 0: 
                case 1: 
                case 2: 
                case 3: 
                case 4: 
                case 5: 
                case 6: 
                case 7:
                    charArray[charIndex] = (char)b;
                    break;
                case 12: 
                case 13:
                    if (this.position == this.limit) {
                        this.require(1);
                    }
                    charArray[charIndex] = (char)((b & 0x1F) << 6 | bytes[this.position++] & 0x3F);
                    break;
                case 14:
                    this.require(2);
                    charArray[charIndex] = (char)((b & 0xF) << 12 | (bytes[this.position++] & 0x3F) << 6 | bytes[this.position++] & 0x3F);
            }
            ++charIndex;
        }
    }

    private String readAscii() {
        byte[] bytes = this.buffer;
        int end = this.position;
        int start = end - 1;
        int bufferLimit = this.limit;
        while (true) {
            if (end == bufferLimit) {
                return this.readAsciiSlow();
            }
            byte b = bytes[end++];
            if ((b & 0x80) != 0) break;
        }
        bytes[end - 1] &= 0x7F;
        String result = new String(bytes, 0, start, end - start);
        bytes[end - 1] |= 0x80;
        this.position = end;
        return result;
    }

    private String readAsciiSlow() {
        --this.position;
        int charCount = this.limit - this.position;
        if (charCount > this.chars.length) {
            this.chars = new char[charCount << 1];
        }
        char[] charArray = this.chars;
        byte[] bytes = this.buffer;
        int current = this.position;
        int charIndex = 0;
        int end = this.limit;
        while (current < end) {
            charArray[charIndex] = (char)bytes[current];
            ++current;
            ++charIndex;
        }
        this.position = this.limit;
        int b;
        while (true) {
            this.require(1);
            b = bytes[this.position++];
            if (charCount == charArray.length) {
                char[] newChars = new char[charCount << 1];
                EditorGlobals.arrayCopy(charArray, 0, newChars, 0, charCount);
                charArray = newChars;
                this.chars = newChars;
            }
            if ((b & 0x80) == 128) break;
            charArray[charCount++] = (char)b;
        }
        charArray[charCount++] = (char)(b & 0x7F);
        return new String(charArray, 0, charCount);
    }

    public float readFloat() throws KryoException {
        return Float.intBitsToFloat(this.readInt());
    }

    public final short readShort() throws KryoException {
        this.require(2);
        return (short)((this.buffer[this.position++] & 0xFF) << 8 | this.buffer[this.position++] & 0xFF);
    }

    public final long readVarLong(boolean optimizePositive) throws KryoException {
        if (this.require(1) < 9) {
            byte nextByte = this.buffer[this.position++];
            long slowResult = nextByte & 0x7F;
            if ((nextByte & 0x80) != 0) {
                this.require(1);
                byte[] slowBytes = this.buffer;
                nextByte = this.buffer[this.position++];
                slowResult |= (long)((nextByte & 0x7F) << 7);
                if ((nextByte & 0x80) != 0) {
                    this.require(1);
                    nextByte = slowBytes[this.position++];
                    slowResult |= (long)((nextByte & 0x7F) << 14);
                    if ((nextByte & 0x80) != 0) {
                        this.require(1);
                        nextByte = slowBytes[this.position++];
                        slowResult |= (long)((nextByte & 0x7F) << 21);
                        if ((nextByte & 0x80) != 0) {
                            this.require(1);
                            nextByte = slowBytes[this.position++];
                            slowResult |= (long)(nextByte & 0x7F) << 28;
                            if ((nextByte & 0x80) != 0) {
                                this.require(1);
                                nextByte = slowBytes[this.position++];
                                slowResult |= (long)(nextByte & 0x7F) << 35;
                                if ((nextByte & 0x80) != 0) {
                                    this.require(1);
                                    nextByte = slowBytes[this.position++];
                                    slowResult |= (long)(nextByte & 0x7F) << 42;
                                    if ((nextByte & 0x80) != 0) {
                                        this.require(1);
                                        nextByte = slowBytes[this.position++];
                                        slowResult |= (long)(nextByte & 0x7F) << 49;
                                        if ((nextByte & 0x80) != 0) {
                                            this.require(1);
                                            nextByte = slowBytes[this.position++];
                                            slowResult |= (long)nextByte << 56;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!optimizePositive) {
                slowResult = slowResult >>> 1 ^ -(slowResult & 1L);
            }
            return slowResult;
        }
        byte b = this.buffer[this.position++];
        long result = b & 0x7F;
        if ((b & 0x80) != 0) {
            byte[] bytes = this.buffer;
            b = this.buffer[this.position++];
            result |= (long)((b & 0x7F) << 7);
            if ((b & 0x80) != 0) {
                b = bytes[this.position++];
                result |= (long)((b & 0x7F) << 14);
                if ((b & 0x80) != 0) {
                    b = bytes[this.position++];
                    result |= (long)((b & 0x7F) << 21);
                    if ((b & 0x80) != 0) {
                        b = bytes[this.position++];
                        result |= (long)(b & 0x7F) << 28;
                        if ((b & 0x80) != 0) {
                            b = bytes[this.position++];
                            result |= (long)(b & 0x7F) << 35;
                            if ((b & 0x80) != 0) {
                                b = bytes[this.position++];
                                result |= (long)(b & 0x7F) << 42;
                                if ((b & 0x80) != 0) {
                                    b = bytes[this.position++];
                                    result |= (long)(b & 0x7F) << 49;
                                    if ((b & 0x80) != 0) {
                                        b = bytes[this.position++];
                                        result |= (long)b << 56;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!optimizePositive) {
            result = result >>> 1 ^ -(result & 1L);
        }
        return result;
    }

    public final boolean readBoolean() throws KryoException {
        this.require(1);
        return this.buffer[this.position++] == 1;
    }

    public final char readChar() throws KryoException {
        this.require(2);
        return (char)((this.buffer[this.position++] & 0xFF) << 8 | this.buffer[this.position++] & 0xFF);
    }

    public final double readDouble() throws KryoException {
        this.require(8);
        byte[] bytes = this.buffer;
        return Double.longBitsToDouble((long)this.buffer[this.position++] << 56 | (long)(bytes[this.position++] & 0xFF) << 48 | (long)(bytes[this.position++] & 0xFF) << 40 | (long)(bytes[this.position++] & 0xFF) << 32 | (long)(bytes[this.position++] & 0xFF) << 24 | (long)((bytes[this.position++] & 0xFF) << 16) | (long)((bytes[this.position++] & 0xFF) << 8) | (long)(bytes[this.position++] & 0xFF));
    }
}

