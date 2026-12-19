package com.ownProject.rigflow.editor.lib.vorbis;

public final class VorbisStaticCodeBook {
    public int dim;
    public int entries;
    public int[] lengthList;
    public int mapType;
    public int qMin;
    public int qDelta;
    int qQuant;
    public int qSequenceP;
    public int[] quantList;

    VorbisStaticCodeBook() {
    }

    public int maptype1QuantVals() {
        int quantVals = (int)Math.floor(Math.pow(this.entries, 1.0 / this.dim));
        while (true) {
            int acc = 1;
            int accNext = 1;
            int i = 0;
            while (i < this.dim) {
                acc *= quantVals;
                accNext *= quantVals + 1;
                ++i;
            }
            if (acc <= this.entries && accNext > this.entries) {
                return quantVals;
            }
            if (acc > this.entries) {
                --quantVals;
                continue;
            }
            ++quantVals;
        }
    }

    public static float float32Unpack(int packed) {
        float mantissa = packed & 0x1FFFFF;
        float exponent = packed & Integer.MIN_VALUE;
        exponent = (packed & 0x7FE00000) >>> 21;
        if ((packed & Integer.MIN_VALUE) != 0) {
            mantissa = -mantissa;
        }
        return VorbisStaticCodeBook.ldexp(mantissa, (int)exponent - 20 - 768);
    }

    private static float ldexp(float value, int exponent) {
        return (float)(value * Math.pow(2.0, exponent));
    }
}

