package com.ownProject.rigflow.editor.lib.vorbis;

public final class AudioByteUtils {
    private static final int[] BIT_MASKS = new int[]{0, 1, 3, 7, 15, 31, 63, 127, 255, 511, 1023, 2047, 4095, 8191, 16383, Short.MAX_VALUE, 65535, 131071, 262143, 524287, 1048575, 0x1FFFFF, 0x3FFFFF, 0x7FFFFF, 0xFFFFFF, 0x1FFFFFF, 0x3FFFFFF, 0x7FFFFFF, 0xFFFFFFF, 0x1FFFFFFF, 0x3FFFFFFF, Integer.MAX_VALUE, -1};
    public int pointer = 0;
    public byte[] buffer = null;
    private int endBit = 0;
    private int endByte = 0;
    public int storage = 0;

    public void readBytes(byte[] target, int byteCount) {
        int index = 0;
        while (byteCount-- != 0) {
            target[index++] = (byte)this.readBits(8);
        }
    }

    public void readInit(byte[] data, int start, int length) {
        this.pointer = start;
        this.buffer = data;
        this.endByte = 0;
        this.endBit = 0;
        this.storage = length;
    }

    public int look(int bitCount) {
        int bitMask = BIT_MASKS[bitCount];
        if (this.endByte + 4 >= this.storage && this.endByte + ((bitCount += this.endBit) - 1) / 8 >= this.storage) {
            return -1;
        }
        int result = (this.buffer[this.pointer] & 0xFF) >>> this.endBit;
        if (bitCount > 8) {
            result |= (this.buffer[this.pointer + 1] & 0xFF) << 8 - this.endBit;
            if (bitCount > 16) {
                result |= (this.buffer[this.pointer + 2] & 0xFF) << 16 - this.endBit;
                if (bitCount > 24) {
                    result |= (this.buffer[this.pointer + 3] & 0xFF) << 24 - this.endBit;
                    if (bitCount > 32 && this.endBit != 0) {
                        result |= (this.buffer[this.pointer + 4] & 0xFF) << 32 - this.endBit;
                    }
                }
            }
        }
        return bitMask & result;
    }

    public void advance(int bitCount) {
        this.pointer += (bitCount += this.endBit) / 8;
        this.endByte += bitCount / 8;
        this.endBit = bitCount & 7;
    }

    public int readBits(int bitCount) {
        int bitMask = BIT_MASKS[bitCount];
        bitCount += this.endBit;
        int result;
        if (this.endByte + 4 >= this.storage) {
            result = -1;
            if (this.endByte + (bitCount - 1) / 8 >= this.storage) {
                this.pointer += bitCount / 8;
                this.endByte += bitCount / 8;
                this.endBit = bitCount & 7;
                return result;
            }
        }
        result = (this.buffer[this.pointer] & 0xFF) >>> this.endBit;
        if (bitCount > 8) {
            result |= (this.buffer[this.pointer + 1] & 0xFF) << 8 - this.endBit;
            if (bitCount > 16) {
                result |= (this.buffer[this.pointer + 2] & 0xFF) << 16 - this.endBit;
                if (bitCount > 24) {
                    result |= (this.buffer[this.pointer + 3] & 0xFF) << 24 - this.endBit;
                    if (bitCount > 32 && this.endBit != 0) {
                        result |= (this.buffer[this.pointer + 4] & 0xFF) << 32 - this.endBit;
                    }
                }
            }
        }
        this.pointer += bitCount / 8;
        this.endByte += bitCount / 8;
        this.endBit = bitCount & 7;
        return result &= bitMask;
    }

    public int readBit() {
        if (this.endByte >= this.storage) {
            int eofResult = -1;
            ++this.endBit;
            if (this.endBit > 7) {
                this.endBit = 0;
                ++this.pointer;
                ++this.endByte;
            }
            return eofResult;
        }
        int bit = this.buffer[this.pointer] >> this.endBit & 1;
        ++this.endBit;
        if (this.endBit > 7) {
            this.endBit = 0;
            ++this.pointer;
            ++this.endByte;
        }
        return bit;
    }
}

