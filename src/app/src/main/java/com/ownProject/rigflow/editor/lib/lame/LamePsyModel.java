package com.ownProject.rigflow.editor.lib.lame;

public class LamePsyModel {
    private LameFft fft = new LameFft();
    private float maMaxI1;
    private float maMaxI2;
    private float maMaxM;

    private float s3FuncX(float bark, float hfSlope) {
        float pivot = 0.0f;
        bark = pivot >= 0.0f ? -bark * 27.0f : (bark *= hfSlope);
        if (bark <= -72.0) {
            return 0.0f;
        }
        return (float)Math.exp(bark * 0.23025851f);
    }

    private float freqToBark(float freq) {
        if (freq < 0.0f) {
            freq = 0.0f;
        }
        float kiloHertz = freq *= 0.001f;
        return 13.0f * (float)Math.atan(0.76 * freq) + 3.5f * (float)Math.atan((kiloHertz * kiloHertz) / 56.25);
    }

    private int initNumline(int[] numlines, int[] bo, int[] bm, float[] bval, float[] bvalWidth, float[] mld, float[] boWeight, float sampleFreq, int blockSize, int[] scalePos, float deltaFreq, int sbMax) {
        float[] bandFreqs = new float[65];
        float sampleFreqFrac = sampleFreq / (sbMax > 15 ? 1152 : 384);
        int[] partition = new int[513];
        sampleFreq /= (float)blockSize;
        int line = 0;
        int partCount = 0;
        int partIndex;
        int endLine;
        for (partIndex = 0; partIndex < 64; ++partIndex) {
            float startBark = this.freqToBark(sampleFreq * line);
            bandFreqs[partIndex] = sampleFreq * line;
            for (endLine = line; this.freqToBark(sampleFreq * endLine) - startBark < 0.34f && endLine <= blockSize / 2; ++endLine) {
            }
            numlines[partIndex] = endLine - line;
            partCount = partIndex + 1;
            while (line < endLine) {
                assert line < 513;
                partition[line++] = partIndex;
            }
            if (line > blockSize / 2) {
                line = blockSize / 2;
                ++partIndex;
                break;
            }
        }
        assert partIndex < 64;
        bandFreqs[partIndex] = sampleFreq * line;
        int sfb;
        for (sfb = 0; sfb < sbMax; ++sfb) {
            int start = scalePos[sfb];
            line = scalePos[sfb + 1];
            endLine = (int)Math.floor(0.5 + deltaFreq * (start - 0.5));
            if (endLine < 0) {
                endLine = 0;
            }
            partIndex = (int)Math.floor(0.5 + deltaFreq * (line - 0.5));
            if (partIndex > blockSize / 2) {
                partIndex = blockSize / 2;
            }
            bm[sfb] = (partition[endLine] + partition[partIndex]) / 2;
            bo[sfb] = partition[partIndex];
            float freqTmp = sampleFreqFrac * line;
            boWeight[sfb] = (freqTmp - bandFreqs[bo[sfb]]) / (bandFreqs[bo[sfb] + 1] - bandFreqs[bo[sfb]]);
            if (boWeight[sfb] < 0.0f) {
                boWeight[sfb] = 0.0f;
            } else if (boWeight[sfb] > 1.0f) {
                boWeight[sfb] = 1.0f;
            }
            freqTmp = this.freqToBark(sampleFreq * scalePos[sfb] * deltaFreq);
            freqTmp = (float)Math.min(freqTmp, 15.5) / 15.5f;
            mld[sfb] = (float)Math.pow(10.0, 1.25 * (1.0 - Math.cos(Math.PI * freqTmp)) - 2.5);
        }
        line = 0;
        for (sfb = 0; sfb < partCount; ++sfb) {
            endLine = numlines[sfb];
            float lowBark = this.freqToBark(sampleFreq * line);
            float highBark = this.freqToBark(sampleFreq * (line + endLine - 1));
            bval[sfb] = 0.5f * (lowBark + highBark);
            lowBark = this.freqToBark(sampleFreq * (line - 0.5f));
            highBark = this.freqToBark(sampleFreq * ((line + endLine) - 0.5f));
            bvalWidth[sfb] = highBark - lowBark;
            line += endLine;
        }
        return partCount;
    }

    private float[] initS3Values(int[][] s3Ind, int npart, float[] bval, float[] bvalWidth, float[] norm, boolean useOldS3) {
        int col = useOldS3 ? 1 : 0;
        float[][] s3 = new float[64][64];
        int nonZeroCount = 0;
        int row;
        float scale;
        if (col != 0) {
            for (row = 0; row < npart; ++row) {
                for (col = 0; col < npart; ++col) {
                    float barkDiff = bval[row] - bval[col];
                    float tempX = barkDiff;
                    tempX = tempX >= 0.0f ? (tempX *= 3.0f) : (float)(tempX * 1.5);
                    float xTerm;
                    if (tempX >= 0.5 && tempX <= 2.5) {
                        float tempCopy = tempX - 0.5f;
                        xTerm = 8.0f * (tempCopy * tempCopy - tempCopy * 2.0f);
                    } else {
                        xTerm = 0.0f;
                    }
                    float tempXCopy = tempX = (float)(tempX + 0.474);
                    float tempY = 15.811389f + 7.5f * tempX - 17.5f * (float)Math.sqrt(1.0 + (tempXCopy * tempXCopy));
                    float spreading;
                    if (tempY <= -60.0) {
                        spreading = 0.0f;
                    } else {
                        tempX = (float)Math.exp((xTerm + tempY) * 0.23025851f);
                        spreading = tempX = (float)(tempX / 0.6609193);
                    }
                    scale = spreading * bvalWidth[col];
                    s3[row][col] = scale * norm[row];
                }
            }
        } else {
            for (col = 0; col < npart; ++col) {
                float hfSlopeCopy = 15.0f + Math.min(21.0f / bval[col], 12.0f);
                double probe = 0.0;
                while (this.s3FuncX((float)probe, hfSlopeCopy) > 1.0E-20) {
                    probe -= 1.0;
                }
                double lower = probe;
                double upper = 0.0;
                while (Math.abs(upper - lower) > 1.0E-12) {
                    probe = (upper + lower) / 2.0;
                    if (this.s3FuncX((float)probe, hfSlopeCopy) > 0.0f) {
                        upper = probe;
                        continue;
                    }
                    lower = probe;
                }
                double lowerLimit = lower;
                probe = 0.0;
                while (this.s3FuncX((float)probe, hfSlopeCopy) > 1.0E-20) {
                    probe += 1.0;
                }
                lower = 0.0;
                upper = probe;
                while (Math.abs(upper - lower) > 1.0E-12) {
                    probe = (upper + lower) / 2.0;
                    if (this.s3FuncX((float)probe, hfSlopeCopy) > 0.0f) {
                        lower = probe;
                        continue;
                    }
                    upper = probe;
                }
                double upperLimit = upper;
                probe = 0.0;
                for (int j = 0; j <= 1000; ++j) {
                    upper = lowerLimit + j * (upperLimit - lowerLimit) / 1000.0;
                    double funcValue = this.s3FuncX((float)upper, hfSlopeCopy);
                    probe += funcValue;
                }
                upper = 1001.0 / (probe * (upperLimit - lowerLimit));
                scale = (float)upper;
                for (int j = 0; j < npart; ++j) {
                    float spread = scale * this.s3FuncX(bval[j] - bval[col], hfSlopeCopy) * bvalWidth[col];
                    s3[j][col] = spread * norm[j];
                }
            }
        }
        for (row = 0; row < npart; ++row) {
            for (col = 0; col < npart && !(s3[row][col] > 0.0f); ++col) {
            }
            s3Ind[row][0] = col;
            for (col = npart - 1; col > 0 && !(s3[row][col] > 0.0f); --col) {
            }
            s3Ind[row][1] = col;
            nonZeroCount += s3Ind[row][1] - s3Ind[row][0] + 1;
        }
        float[] packed = new float[nonZeroCount];
        int packedIndex = 0;
        for (int j = 0; j < npart; ++j) {
            for (col = s3Ind[j][0]; col <= s3Ind[j][1]; ++col) {
                packed[packedIndex++] = s3[j][col];
            }
        }
        return packed;
    }

    private float stereoDemask(double freq) {
        double arg = this.freqToBark((float)freq);
        arg = Math.min(arg, 15.5) / 15.5;
        return (float)Math.pow(10.0, 1.25 * (1.0 - Math.cos(arg * Math.PI)) - 2.5);
    }

    public final int psymodelInit(LameGlobalFlags globalFlags) {
        LameInternalFlags internalFlags = globalFlags.internalFlags;
        boolean useOldS3 = true;
        float bvlA = 13.0f;
        float bvlB = 24.0f;
        float snrLongA = 0.0f;
        float snrLongB = 0.0f;
        float snrShortA = -8.25f;
        float snrShortB = -4.5f;
        float[] bval = new float[64];
        float[] bvalWidth = new float[64];
        float[] norm = new float[64];
        float sampleFreq = globalFlags.outSampleRate;
        switch (globalFlags.experimentalZ) {
            case 0:
            default:
                useOldS3 = true;
                break;
            case 1:
                useOldS3 = globalFlags.vbrMode != LameVbrMode.VBR_MTRH && globalFlags.vbrMode != LameVbrMode.VBR_MT;
                break;
            case 2:
                useOldS3 = false;
                break;
            case 3:
                bvlA = 8.0f;
                snrLongA = -1.75f;
                snrLongB = -0.0125f;
                snrShortA = -8.25f;
                snrShortB = -2.25f;
        }
        internalFlags.msEnerRatioOld = 0.25f;
        internalFlags.blockTypeOld[0] = internalFlags.blockTypeOld[1] = 0;
        int i;
        for (i = 0; i < 4; ++i) {
            int j;
            for (j = 0; j < 64; ++j) {
                internalFlags.nbLong1[i][j] = 1.0E20f;
                internalFlags.nbLong2[i][j] = 1.0E20f;
                internalFlags.nbShort1[i][j] = internalFlags.nbShort2[i][j] = 1.0f;
            }
            for (j = 0; j < 22; ++j) {
                internalFlags.energies[i].longSfb[j] = 1.0E20f;
                internalFlags.maskingThresholds[i].longSfb[j] = 1.0E20f;
            }
            for (j = 0; j < 3; ++j) {
                for (int sb = 0; sb < 13; ++sb) {
                    internalFlags.energies[i].shortSfb[sb][j] = 1.0E20f;
                    internalFlags.maskingThresholds[i].shortSfb[sb][j] = 1.0E20f;
                }
                internalFlags.nsPsy.lastAttacks[i] = 0;
            }
            for (j = 0; j < 9; ++j) {
                internalFlags.nsPsy.lastEnSubshort[i][j] = 10.0f;
            }
        }
        internalFlags.loudnessSqSave[0] = internalFlags.loudnessSqSave[1] = 0.0f;
        internalFlags.npartLong = this.initNumline(internalFlags.numlinesLong, internalFlags.boLong, internalFlags.bmLong, bval, bvalWidth, internalFlags.mldLong, internalFlags.psyAdjust.boLongWeight, sampleFreq, 1024, internalFlags.scaleFactorBands.longBounds, 0.8888889f, 22);
        assert internalFlags.npartLong < 64;
        for (i = 0; i < internalFlags.npartLong; ++i) {
            double snrLong = snrLongA;
            if (bval[i] >= bvlA) {
                snrLong = snrLongB * (bval[i] - bvlA) / (bvlB - bvlA) + snrLongA * (bvlB - bval[i]) / (bvlB - bvlA);
            }
            norm[i] = (float)Math.pow(10.0, snrLong / 10.0);
            if (internalFlags.numlinesLong[i] > 0) {
                internalFlags.rnumlinesLong[i] = 1.0f / internalFlags.numlinesLong[i];
            } else {
                internalFlags.rnumlinesLong[i] = 0.0f;
            }
        }
        internalFlags.s3Long = this.initS3Values(internalFlags.s3IndLong, internalFlags.npartLong, bval, bvalWidth, norm, useOldS3);
        int line = 0;
        for (i = 0; i < internalFlags.npartLong; ++i) {
            double minAth = 3.4028234663852886E38;
            int lineInBand = 0;
            while (lineInBand < internalFlags.numlinesLong[i]) {
                float lineFreq = sampleFreq * line / 1024000.0f;
                snrLongA = this.athFormula(lineFreq * 1000.0f, globalFlags) - 20.0f;
                snrLongA = (float)Math.pow(10.0, 0.1 * snrLongA);
                snrLongA *= (float)internalFlags.numlinesLong[i];
                if (minAth > snrLongA) {
                    minAth = snrLongA;
                }
                ++lineInBand;
                ++line;
            }
            internalFlags.ath.cbLong[i] = (float)minAth;
            minAth = -20.0f + bval[i] * 20.0f / 10.0f;
            if (minAth > 6.0) {
                minAth = 100.0;
            }
            if (minAth < -15.0) {
                minAth = -15.0;
            }
            minAth -= 8.0;
            internalFlags.minvalLong[i] = (float)(Math.pow(10.0, minAth / 10.0) * internalFlags.numlinesLong[i]);
        }
        internalFlags.npartShort = this.initNumline(internalFlags.numlinesShort, internalFlags.boShort, internalFlags.bmShort, bval, bvalWidth, internalFlags.mldShort, internalFlags.psyAdjust.boShortWeight, sampleFreq, 256, internalFlags.scaleFactorBands.shortBounds, 0.6666667f, 13);
        assert internalFlags.npartShort < 64;
        line = 0;
        for (i = 0; i < internalFlags.npartShort; ++i) {
            double snrShort = snrShortA;
            if (bval[i] >= bvlA) {
                snrShort = snrShortB * (bval[i] - bvlA) / (bvlB - bvlA) + snrShortA * (bvlB - bval[i]) / (bvlB - bvlA);
            }
            norm[i] = (float)Math.pow(10.0, snrShort / 10.0);
            double minAthShort = 3.4028234663852886E38;
            int lineInShortBand = 0;
            while (lineInShortBand < internalFlags.numlinesShort[i]) {
                snrLongB = sampleFreq * line / 256000.0f;
                snrLongB = this.athFormula(snrLongB * 1000.0f, globalFlags) - 20.0f;
                snrLongB = (float)Math.pow(10.0, 0.1 * snrLongB);
                snrLongB *= (float)internalFlags.numlinesShort[i];
                if (minAthShort > snrLongB) {
                    minAthShort = snrLongB;
                }
                ++lineInShortBand;
                ++line;
            }
            internalFlags.ath.cbShort[i] = (float)minAthShort;
            minAthShort = -7.0 + bval[i] * 7.0 / 12.0;
            if (bval[i] > 12.0f) {
                minAthShort *= 1.0 + Math.log(minAthShort + 1.0) * 3.1;
            }
            if (bval[i] < 12.0f) {
                minAthShort *= 1.0 + Math.log(1.0 - minAthShort) * 2.3;
            }
            if (minAthShort < -15.0) {
                minAthShort = -15.0;
            }
            minAthShort -= 8.0;
            internalFlags.minvalShort[i] = (float)Math.pow(10.0, minAthShort / 10.0) * (float)internalFlags.numlinesShort[i];
        }
        internalFlags.s3Short = this.initS3Values(internalFlags.s3IndShort, internalFlags.npartShort, bval, bvalWidth, norm, useOldS3);
        this.maMaxI1 = (float)Math.pow(10.0, 0.5625);
        this.maMaxI2 = (float)Math.pow(10.0, 1.5);
        this.maMaxM = (float)Math.pow(10.0, 1.5);
        this.fft.init();
        internalFlags.decay = (float)Math.exp(-2.3025851249694824 / ((0.01f * sampleFreq) / 192.0));
        float msfix = 3.5f;
        if ((globalFlags.expNspsytune & 2) != 0) {
            msfix = 1.0f;
        }
        if (Math.abs(globalFlags.msFix) > 0.0) {
            msfix = globalFlags.msFix;
        }
        globalFlags.msFix = msfix;
        int band;
        for (band = 0; band < internalFlags.npartLong; ++band) {
            if (internalFlags.s3IndLong[band][1] <= internalFlags.npartLong - 1) continue;
            internalFlags.s3IndLong[band][1] = internalFlags.npartLong - 1;
        }
        msfix = 576.0f * internalFlags.modeGranules / sampleFreq;
        internalFlags.ath.decay = (float)Math.pow(10.0, -1.2 * msfix);
        internalFlags.ath.adjust = 0.01f;
        internalFlags.ath.adjustLimit = 1.0f;
        assert internalFlags.boLong[21] <= internalFlags.npartLong;
        assert internalFlags.boShort[12] <= internalFlags.npartShort;
        if (globalFlags.athType != -1) {
            float freqStep = globalFlags.outSampleRate / 1024.0f;
            float athSum = 0.0f;
            float freq = 0.0f;
            int freqIndex;
            for (freqIndex = 0; freqIndex < 512; ++freqIndex) {
                freq += freqStep;
                internalFlags.ath.eqlWeight[freqIndex] = 1.0f / (float)Math.pow(10.0, this.athFormula(freq, globalFlags) / 10.0f);
                athSum += internalFlags.ath.eqlWeight[freqIndex];
            }
            athSum = 1.0f / athSum;
            freqIndex = 512;
            while (--freqIndex >= 0) {
                internalFlags.ath.eqlWeight[freqIndex] *= athSum;
            }
        }
        line = 0;
        for (band = 0; band < internalFlags.npartShort; ++band) {
            for (int shortLine = 0; shortLine < internalFlags.numlinesShort[band]; ++shortLine) {
                ++line;
            }
        }
        assert line == 129;
        line = 0;
        for (band = 0; band < internalFlags.npartLong; ++band) {
            for (int longLine = 0; longLine < internalFlags.numlinesLong[band]; ++longLine) {
                ++line;
            }
        }
        assert line == 513;
        line = 0;
        int part;
        for (part = 0; part < internalFlags.npartLong; ++part) {
            float centerFreqLong = sampleFreq * (line + internalFlags.numlinesLong[part] / 2) / 1024.0f;
            internalFlags.mldCbLong[part] = this.stereoDemask(centerFreqLong);
            line += internalFlags.numlinesLong[part];
        }
        while (part < 64) {
            internalFlags.mldCbLong[part] = 1.0f;
            ++part;
        }
        line = 0;
        for (part = 0; part < internalFlags.npartShort; ++part) {
            float centerFreqShort = sampleFreq * (line + internalFlags.numlinesShort[part] / 2) / 256.0f;
            internalFlags.mldCbShort[part] = this.stereoDemask(centerFreqShort);
            line += internalFlags.numlinesShort[part];
        }
        while (part < 64) {
            internalFlags.mldCbShort[part] = 1.0f;
            ++part;
        }
        return 0;
    }

    private float athFormulaGb(float freq, float curveShape) {
        if (freq < -0.3) {
            freq = 3410.0f;
        }
        freq /= 1000.0f;
        freq = (float)Math.max(0.1, freq);
        freq = 3.64f * (float)Math.pow(freq, -0.8) - 6.8f * (float)Math.exp(-0.6 * Math.pow(freq - 3.4, 2.0)) + 6.0f * (float)Math.exp(-0.15 * Math.pow(freq - 8.7, 2.0)) + (0.6f + 0.04f * curveShape) * 0.001f * (float)Math.pow(freq, 4.0);
        return freq;
    }

    public final float athFormula(float freq, LameGlobalFlags globalFlags) {
        switch (globalFlags.athType) {
            case 0:
                freq = this.athFormulaGb(freq, 9.0f);
                break;
            case 1:
                freq = this.athFormulaGb(freq, -1.0f);
                break;
            case 2:
                freq = this.athFormulaGb(freq, 0.0f);
                break;
            case 3:
                freq = this.athFormulaGb(freq, 1.0f) + 6.0f;
                break;
            case 4:
                freq = this.athFormulaGb(freq, globalFlags.athCurve);
                break;
            default:
                freq = this.athFormulaGb(freq, 0.0f);
        }
        return freq;
    }
}

