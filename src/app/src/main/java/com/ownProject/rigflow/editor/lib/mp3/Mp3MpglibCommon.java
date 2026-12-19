package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3MpglibCommon {
    public static final int[][][] tabsel123 = new int[][][]{new int[][]{{0, 32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448}, {0, 32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384}, {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320}}, new int[][]{{0, 32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256}, {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160}, {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160}}};
    public static final int[] freqs = new int[]{44100, 48000, 32000, 22050, 24000, 16000, 11025, 12000, 8000};
    public float[][] muls = new float[27][64];

    public int getBits(Mp3MpglibState mp, int bitCount) {
        if (bitCount <= 0 || null == mp.wordPointer) {
            return 0;
        }
        long bits = mp.wordPointer[mp.wordPointerPos] & 0xFF;
        bits <<= 8;
        bits |= (long)(mp.wordPointer[mp.wordPointerPos + 1] & 0xFF);
        bits <<= 8;
        bits |= (long)(mp.wordPointer[mp.wordPointerPos + 2] & 0xFF);
        bits <<= mp.bitIndex;
        bits &= 0xFFFFFFL;
        mp.bitIndex += bitCount;
        mp.wordPointerPos += mp.bitIndex >> 3;
        mp.bitIndex &= 7;
        return (int)(bits >>= 24 - bitCount);
    }

    public int readBits(Mp3MpglibState mp, int bitCount) {
        long bits = mp.wordPointer[mp.wordPointerPos] & 0xFF;
        bits <<= 8;
        bits |= (long)(mp.wordPointer[mp.wordPointerPos + 1] & 0xFF);
        bits <<= mp.bitIndex;
        bits &= 0xFFFFL;
        mp.bitIndex += bitCount;
        mp.wordPointerPos += mp.bitIndex >> 3;
        mp.bitIndex &= 7;
        return (int)(bits >>= 16 - bitCount);
    }
}

