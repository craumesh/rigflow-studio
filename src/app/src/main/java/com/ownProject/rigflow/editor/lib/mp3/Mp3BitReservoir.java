package com.ownProject.rigflow.editor.lib.mp3;

final class Mp3BitReservoir {
    int writeOffset = 0;
    int totalBits = 0;
    int readIndex = 0;
    final int[] buffer = new int[32768];

    public int getTotalBits() {
        return this.totalBits;
    }

    public int readBits(int bitCount) {
        this.totalBits += bitCount;
        int result = 0;
        int index = this.readIndex;
        if (index + bitCount < 32768) {
            while (bitCount-- > 0) {
                result <<= 1;
                result |= this.buffer[index++] != 0 ? 1 : 0;
            }
        } else {
            while (bitCount-- > 0) {
                result <<= 1;
                result |= this.buffer[index] != 0 ? 1 : 0;
                index = index + 1 & Short.MAX_VALUE;
            }
        }
        this.readIndex = index;
        return result;
    }

    public int readBit() {
        ++this.totalBits;
        int bit = this.buffer[this.readIndex];
        this.readIndex = this.readIndex + 1 & Short.MAX_VALUE;
        return bit;
    }
}

