package com.ownProject.rigflow.editor.lib.lame;

public class LameQuantizePvt {
    private float[] pow43 = new float[8208];
    private float[] adj43 = new float[8208];
    private float[] pow20 = new float[374];
    private float[] ipow20 = new float[257];
    public final LameScaleFactorBands[] sfBandIndex = new LameScaleFactorBands[]{new LameScaleFactorBands(new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new int[]{0, 4, 8, 12, 18, 24, 32, 42, 56, 74, 100, 132, 174, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 114, 136, 162, 194, 232, 278, 332, 394, 464, 540, 576}, new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 136, 180, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 134, 174, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 52, 62, 74, 90, 110, 134, 162, 196, 238, 288, 342, 418, 576}, new int[]{0, 4, 8, 12, 16, 22, 30, 40, 52, 66, 84, 106, 136, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 42, 50, 60, 72, 88, 106, 128, 156, 190, 230, 276, 330, 384, 576}, new int[]{0, 4, 8, 12, 16, 22, 28, 38, 50, 64, 80, 100, 126, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 54, 66, 82, 102, 126, 156, 194, 240, 296, 364, 448, 550, 576}, new int[]{0, 4, 8, 12, 16, 22, 30, 42, 58, 78, 104, 138, 180, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 134, 174, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 134, 174, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0}), new LameScaleFactorBands(new int[]{0, 12, 24, 36, 48, 60, 72, 88, 108, 132, 160, 192, 232, 280, 336, 400, 476, 566, 568, 570, 572, 574, 576}, new int[]{0, 8, 16, 24, 36, 52, 72, 96, 124, 160, 162, 164, 166, 192}, new int[]{0, 0, 0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0, 0, 0})};
    LameHuffmanBitCounter huffmanBitCounter;
    LameReservoir reservoir;
    LamePsyModel psyModel;

    private float athMdct(LameGlobalFlags globalFlags, float freq) {
        freq = this.psyModel.athFormula(freq, globalFlags);
        freq -= 100.0f;
        freq = (float)Math.pow(10.0, freq / 10.0 + globalFlags.athLower);
        return freq;
    }

    public final void iterationInit(LameGlobalFlags globalFlags) {
        LameInternalFlags internalFlags = globalFlags.internalFlags;
        LameSideInfo sideInfo = internalFlags.sideInfo;
        if (internalFlags.iterationInitDone == 0) {
            internalFlags.iterationInitDone = 1;
            sideInfo.mainDataBegin = 0;
            float[] athLong = globalFlags.internalFlags.ath.longSfb;
            float[] athPsfb21 = globalFlags.internalFlags.ath.psfb21;
            float[] athShort = globalFlags.internalFlags.ath.shortSfb;
            float[] athPsfb12 = globalFlags.internalFlags.ath.psfb12;
            LameInternalFlags athInternalFlags = globalFlags.internalFlags;
            float samplingFrequency = globalFlags.outSampleRate;
            int end;
            int line;
            int sfb;
            float athValue;
            for (sfb = 0; sfb < 22; ++sfb) {
                line = athInternalFlags.scaleFactorBands.longBounds[sfb];
                end = athInternalFlags.scaleFactorBands.longBounds[sfb + 1];
                athLong[sfb] = Float.MAX_VALUE;
                while (line < end) {
                    athValue = line * samplingFrequency / 1152.0f;
                    athValue = this.athMdct(globalFlags, athValue);
                    athLong[sfb] = Math.min(athLong[sfb], athValue);
                    ++line;
                }
            }
            for (sfb = 0; sfb < 6; ++sfb) {
                line = athInternalFlags.scaleFactorBands.psfb21Bounds[sfb];
                end = athInternalFlags.scaleFactorBands.psfb21Bounds[sfb + 1];
                athPsfb21[sfb] = Float.MAX_VALUE;
                while (line < end) {
                    athValue = line * samplingFrequency / 1152.0f;
                    athValue = this.athMdct(globalFlags, athValue);
                    athPsfb21[sfb] = Math.min(athPsfb21[sfb], athValue);
                    ++line;
                }
            }
            for (sfb = 0; sfb < 13; ++sfb) {
                line = athInternalFlags.scaleFactorBands.shortBounds[sfb];
                end = athInternalFlags.scaleFactorBands.shortBounds[sfb + 1];
                athShort[sfb] = Float.MAX_VALUE;
                while (line < end) {
                    athValue = line * samplingFrequency / 384.0f;
                    athValue = this.athMdct(globalFlags, athValue);
                    athShort[sfb] = Math.min(athShort[sfb], athValue);
                    ++line;
                }
                int shortSfb = sfb;
                athShort[shortSfb] = athShort[shortSfb] * (athInternalFlags.scaleFactorBands.shortBounds[sfb + 1] - athInternalFlags.scaleFactorBands.shortBounds[sfb]);
            }
            sfb = 0;
            while (sfb < 6) {
                line = athInternalFlags.scaleFactorBands.psfb12Bounds[sfb];
                end = athInternalFlags.scaleFactorBands.psfb12Bounds[sfb + 1];
                athPsfb12[sfb] = Float.MAX_VALUE;
                while (line < end) {
                    athValue = line * samplingFrequency / 384.0f;
                    athValue = this.athMdct(globalFlags, athValue);
                    athPsfb12[sfb] = Math.min(athPsfb12[sfb], athValue);
                    ++line;
                }
                int psfbIndex = sfb++;
                athPsfb12[psfbIndex] = athPsfb12[psfbIndex] * (athInternalFlags.scaleFactorBands.shortBounds[13] - athInternalFlags.scaleFactorBands.shortBounds[12]);
            }
            if (globalFlags.noAth) {
                for (sfb = 0; sfb < 22; ++sfb) {
                    athLong[sfb] = 1.0E-20f;
                }
                for (sfb = 0; sfb < 6; ++sfb) {
                    athPsfb21[sfb] = 1.0E-20f;
                }
                for (sfb = 0; sfb < 13; ++sfb) {
                    athShort[sfb] = 1.0E-20f;
                }
                for (sfb = 0; sfb < 6; ++sfb) {
                    athPsfb12[sfb] = 1.0E-20f;
                }
            }
            athInternalFlags.ath.floor = 10.0f * (float)Math.log10(this.athMdct(globalFlags, -1.0f));
            this.pow43[0] = 0.0f;
            int i = 1;
            while (i < 8208) {
                int powIndex = i++;
                this.pow43[powIndex] = (float)Math.pow(powIndex, 1.3333333333333333);
            }
            for (i = 0; i < 8207; ++i) {
                int adjIndex = i;
                this.adj43[adjIndex] = (float)((adjIndex + 1) - Math.pow(0.5 * (this.pow43[i] + this.pow43[i + 1]), 0.75));
            }
            this.adj43[i] = 0.5f;
            for (i = 0; i < 257; ++i) {
                this.ipow20[i] = (float)Math.pow(2.0, (i - 210) * -0.1875);
            }
            for (i = 0; i <= 373; ++i) {
                this.pow20[i] = (float)Math.pow(2.0, (i - 210 - 116) * 0.25);
            }
            LameHuffmanBitCounter bitCounter = this.huffmanBitCounter;
            for (int j = 2; j <= 576; j += 2) {
                int bvIndex = 0;
                while (internalFlags.scaleFactorBands.longBounds[++bvIndex] < j) {
                }
                int regionIndex = bitCounter.subdvTable[bvIndex][0];
                while (internalFlags.scaleFactorBands.longBounds[regionIndex + 1] > j) {
                    --regionIndex;
                }
                if (regionIndex < 0) {
                    regionIndex = bitCounter.subdvTable[bvIndex][0];
                }
                internalFlags.bvScf[j - 2] = regionIndex;
                regionIndex = bitCounter.subdvTable[bvIndex][1];
                while (internalFlags.scaleFactorBands.longBounds[regionIndex + internalFlags.bvScf[j - 2] + 2] > j) {
                    --regionIndex;
                }
                if (regionIndex < 0) {
                    regionIndex = bitCounter.subdvTable[bvIndex][1];
                }
                internalFlags.bvScf[j - 1] = regionIndex;
            }
            int tuneValue = globalFlags.expNspsytune >> 2 & 0x3F;
            if (tuneValue >= 32) {
                tuneValue -= 64;
            }
            float bass = (float)Math.pow(10.0, tuneValue / 4.0 / 10.0);
            tuneValue = globalFlags.expNspsytune >> 8 & 0x3F;
            if (tuneValue >= 32) {
                tuneValue -= 64;
            }
            float alto = (float)Math.pow(10.0, tuneValue / 4.0 / 10.0);
            tuneValue = globalFlags.expNspsytune >> 14 & 0x3F;
            if (tuneValue >= 32) {
                tuneValue -= 64;
            }
            float treble = (float)Math.pow(10.0, tuneValue / 4.0 / 10.0);
            tuneValue = globalFlags.expNspsytune >> 20 & 0x3F;
            if (tuneValue >= 32) {
                tuneValue -= 64;
            }
            float sfb21 = treble * (float)Math.pow(10.0, tuneValue / 4.0 / 10.0);
            for (tuneValue = 0; tuneValue < 22; ++tuneValue) {
                float longFactor = tuneValue <= 6 ? bass : (tuneValue <= 13 ? alto : (tuneValue <= 20 ? treble : sfb21));
                internalFlags.nsPsy.longFact[tuneValue] = longFactor;
            }
            for (tuneValue = 0; tuneValue < 13; ++tuneValue) {
                float shortFactor = tuneValue <= 5 ? bass : (tuneValue <= 10 ? alto : (tuneValue <= 11 ? treble : sfb21));
                internalFlags.nsPsy.shortFact[tuneValue] = shortFactor;
            }
        }
    }
}

