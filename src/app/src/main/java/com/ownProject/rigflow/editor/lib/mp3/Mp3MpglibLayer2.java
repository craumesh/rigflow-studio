package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3MpglibLayer2 {
    private static final double[] mulmul = new double[]{0.0, -0.6666666666666666, 0.6666666666666666, 0.2857142857142857, 0.13333333333333333, 0.06451612903225806, 0.031746031746031744, 0.015748031496062992, 0.00784313725490196, 0.003913894324853229, 0.0019550342130987292, 9.770395701025891E-4, 4.884004884004884E-4, 2.4417043096081065E-4, 1.2207776353537203E-4, 6.103701895199438E-5, 3.0518043793392844E-5, -0.8, -0.4, 0.4, 0.8, -0.8888888888888888, -0.4444444444444444, -0.2222222222222222, 0.2222222222222222, 0.4444444444444444, 0.8888888888888888};
    private static final int[][][] translate = new int[][][]{new int[][]{{0, 2, 2, 2, 2, 2, 2, 0, 0, 0, 1, 1, 1, 1, 1, 0}, {0, 2, 2, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0}}, new int[][]{{0, 2, 2, 2, 2, 2, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 2, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}}, new int[][]{{0, 3, 3, 3, 3, 3, 3, 0, 0, 0, 1, 1, 1, 1, 1, 0}, {0, 3, 3, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0}}};
    private final int[] group3Table = new int[96];
    private final int[] group5Table = new int[384];
    private final int[] group9Table = new int[3072];
    private final int[][] groupTables = new int[][]{this.group3Table, this.group5Table, this.group9Table};
    private final int[][] groupTablesByLevels = new int[][]{null, null, null, this.group3Table, null, this.group5Table, null, null, null, this.group9Table};
    private final int[][] base = new int[][]{{1, 0, 2}, {17, 18, 0, 19, 20}, {21, 1, 22, 23, 0, 24, 25, 2, 26}};
    private final int[] tableLengths = new int[]{3, 5, 9};
    private final Mp3Layer2AllocEntry[][] allocTables = new Mp3Layer2AllocEntry[][]{Mp3Layer2AllocTables.alloc0, Mp3Layer2AllocTables.alloc1, Mp3Layer2AllocTables.alloc2, Mp3Layer2AllocTables.alloc3, Mp3Layer2AllocTables.alloc4};
    private final int[] sbLimits = new int[]{27, 30, 8, 12, 30};
    private Mp3MpglibCommon common;
    private int tablePos;
    private int[] scfsiBuffer = new int[64];

    public Mp3MpglibLayer2(Mp3MpglibCommon commonTables) {
        this.common = commonTables;
    }

    public void initLayer2() {
        int exponent;
        int len;
        int i;
        int k;
        for (i = 0; i < 3; ++i) {
            this.tablePos = 0;
            len = this.tableLengths[i];
            for (exponent = 0; exponent < len; ++exponent) {
                for (k = 0; k < len; ++k) {
                    for (int j = 0; j < len; ++j) {
                        this.groupTables[i][this.tablePos++] = this.base[i][j];
                        this.groupTables[i][this.tablePos++] = this.base[i][k];
                        this.groupTables[i][this.tablePos++] = this.base[i][exponent];
                    }
                }
            }
        }
        for (k = 0; k < 27; ++k) {
            double multiplier = mulmul[k];
            float[] table = this.common.muls[k];
            len = 0;
            exponent = 3;
            i = 0;
            while (i < 63) {
                table[len++] = (float)(multiplier * Math.pow(2.0, exponent / 3.0));
                ++i;
                --exponent;
            }
            table[len++] = 0.0f;
        }
    }

    public int decodeLayer2(Mp3MpglibState mp, float[] pcmSample, Mp3ProcessedBytes pcmPoint, Mp3SynthFunction synth) {
        int clip = 0;
        float[][][] fraction = new float[2][4][32];
        int[] bitAlloc = new int[64];
        int[] scaleIndices = new int[192];
        Mp3FrameParams frame = mp.frame;
        int channels = frame.channels;
        int single = frame.singleChannel;
        int tableIndex = frame.lsf != 0 ? 4 : translate[frame.samplingFrequency][2 - frame.channels][frame.bitrateIndex];
        int sblim = this.sbLimits[tableIndex];
        frame.allocTable = this.allocTables[tableIndex];
        frame.subbandLimit = sblim;
        frame.jointStereoBound = frame.mode == 1 ? (frame.modeExtension << 2) + 4 : frame.subbandLimit;
        if (channels == 1 || single == 3) {
            single = 0;
        }
        // read the bit allocations and the scale factor selection
        int scaleOutPos = 0;
        int stereo = frame.channels - 1;
        int sblimit = frame.subbandLimit;
        int jsbound = frame.jointStereoBound;
        int sblimitTotal = frame.subbandLimit << stereo;
        int allocPos = 0;
        int bitAllocPos = 0;
        if (stereo != 0) {
            for (int sb = jsbound; sb != 0; --sb) {
                int step = frame.allocTable[allocPos].bits;
                bitAlloc[bitAllocPos++] = (char)this.common.getBits(mp, step);
                bitAlloc[bitAllocPos++] = (char)this.common.getBits(mp, step);
                allocPos += 1 << step;
            }
            for (int sb = sblimit - jsbound; sb != 0; --sb) {
                int step = frame.allocTable[allocPos].bits;
                bitAlloc[bitAllocPos] = (char)this.common.getBits(mp, step);
                bitAlloc[bitAllocPos + 1] = bitAlloc[bitAllocPos];
                bitAllocPos += 2;
                allocPos += 1 << step;
            }
            bitAllocPos = 0;
            int scfsiPos = 0;
            for (int sb = sblimitTotal; sb != 0; --sb) {
                if (bitAlloc[bitAllocPos++] == 0) continue;
                this.scfsiBuffer[scfsiPos++] = (char)this.common.readBits(mp, 2);
            }
        } else {
            for (int sb = sblimit; sb != 0; --sb) {
                int step = frame.allocTable[allocPos].bits;
                bitAlloc[bitAllocPos++] = (char)this.common.getBits(mp, step);
                allocPos += 1 << step;
            }
            bitAllocPos = 0;
            int scfsiPos = 0;
            for (int sb = sblimit; sb != 0; --sb) {
                if (bitAlloc[bitAllocPos++] == 0) continue;
                this.scfsiBuffer[scfsiPos++] = (char)this.common.readBits(mp, 2);
            }
        }
        // read the scale factors
        bitAllocPos = 0;
        int scfsiPos = 0;
        for (int sb = sblimitTotal; sb != 0; --sb) {
            if (bitAlloc[bitAllocPos++] == 0) continue;
            switch (this.scfsiBuffer[scfsiPos++]) {
                case 0:
                    scaleIndices[scaleOutPos++] = this.common.readBits(mp, 6);
                    scaleIndices[scaleOutPos++] = this.common.readBits(mp, 6);
                    scaleIndices[scaleOutPos++] = this.common.readBits(mp, 6);
                    continue;
                case 1: {
                    int scale = this.common.readBits(mp, 6);
                    scaleIndices[scaleOutPos++] = scale;
                    scaleIndices[scaleOutPos++] = scale;
                    scaleIndices[scaleOutPos++] = this.common.readBits(mp, 6);
                    continue;
                }
                case 2: {
                    int scale = this.common.readBits(mp, 6);
                    scaleIndices[scaleOutPos++] = scale;
                    scaleIndices[scaleOutPos++] = scale;
                    scaleIndices[scaleOutPos++] = scale;
                    continue;
                }
                default: {
                    scaleIndices[scaleOutPos++] = this.common.readBits(mp, 6);
                    int scale = this.common.readBits(mp, 6);
                    scaleIndices[scaleOutPos++] = scale;
                    scaleIndices[scaleOutPos++] = scale;
                }
            }
        }
        // dequantize the samples in 12 groups of three and synthesize them
        for (int i = 0; i < 12; ++i) {
            int scaleRow = i >> 2;
            int scalePos = 0;
            int frameChannels = frame.channels;
            int subbandLimit = frame.subbandLimit;
            int jointStereoBound = frame.jointStereoBound;
            int allocBase = 0;
            int bitAllocIdx = 0;
            int sb = 0;
            while (sb < jointStereoBound) {
                int allocStep = frame.allocTable[allocBase].bits;
                for (int ch = 0; ch < frameChannels; ++ch) {
                    int ba = bitAlloc[bitAllocIdx++];
                    if (ba != 0) {
                        int allocEntry = allocBase + ba;
                        int bits = frame.allocTable[allocEntry].bits;
                        int d1 = frame.allocTable[allocEntry].quantStep;
                        if (d1 < 0) {
                            float factor = this.common.muls[bits][scaleIndices[scalePos + scaleRow]];
                            fraction[ch][0][sb] = (this.common.getBits(mp, bits) + d1) * factor;
                            fraction[ch][1][sb] = (this.common.getBits(mp, bits) + d1) * factor;
                            fraction[ch][2][sb] = (this.common.getBits(mp, bits) + d1) * factor;
                        } else {
                            int scale = scaleIndices[scalePos + scaleRow];
                            int group = this.common.getBits(mp, bits);
                            int groupPos = group + group + group;
                            fraction[ch][0][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos++]][scale];
                            fraction[ch][1][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos++]][scale];
                            fraction[ch][2][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos]][scale];
                        }
                        scalePos += 3;
                        continue;
                    }
                    fraction[ch][0][sb] = fraction[ch][1][sb] = fraction[ch][2][sb] = 0.0f;
                }
                ++sb;
                allocBase += 1 << allocStep;
            }
            sb = jointStereoBound;
            while (sb < subbandLimit) {
                int allocStep = frame.allocTable[allocBase].bits;
                ++bitAllocIdx;
                int ba = bitAlloc[bitAllocIdx++];
                if (ba != 0) {
                    int allocEntry = allocBase + ba;
                    int bits = frame.allocTable[allocEntry].bits;
                    int d1 = frame.allocTable[allocEntry].quantStep;
                    if (d1 < 0) {
                        float jointFactor = this.common.muls[bits][scaleIndices[scalePos + scaleRow + 3]];
                        fraction[0][0][sb] = this.common.getBits(mp, bits) + d1;
                        fraction[1][0][sb] = fraction[0][0][sb] * jointFactor;
                        fraction[0][1][sb] = this.common.getBits(mp, bits) + d1;
                        fraction[1][1][sb] = fraction[0][1][sb] * jointFactor;
                        fraction[0][2][sb] = this.common.getBits(mp, bits) + d1;
                        fraction[1][2][sb] = fraction[0][2][sb] * jointFactor;
                        jointFactor = this.common.muls[bits][scaleIndices[scalePos + scaleRow]];
                        fraction[0][0][sb] *= jointFactor;
                        fraction[0][1][sb] *= jointFactor;
                        fraction[0][2][sb] *= jointFactor;
                    } else {
                        int scaleLeft = scaleIndices[scalePos + scaleRow];
                        int scaleRight = scaleIndices[scalePos + scaleRow + 3];
                        int group = this.common.getBits(mp, bits);
                        int groupPos = group + group + group;
                        fraction[0][0][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos]][scaleLeft];
                        fraction[1][0][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos++]][scaleRight];
                        fraction[0][1][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos]][scaleLeft];
                        fraction[1][1][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos++]][scaleRight];
                        fraction[0][2][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos]][scaleLeft];
                        fraction[1][2][sb] = this.common.muls[this.groupTablesByLevels[d1][groupPos]][scaleRight];
                    }
                    scalePos += 6;
                } else {
                    fraction[0][0][sb] = fraction[0][1][sb] = fraction[0][2][sb] = fraction[1][0][sb] = fraction[1][1][sb] = fraction[1][2][sb] = 0.0f;
                }
                ++sb;
                allocBase += 1 << allocStep;
            }
            for (sb = subbandLimit; sb < 32; ++sb) {
                for (int ch = 0; ch < frameChannels; ++ch) {
                    fraction[ch][0][sb] = fraction[ch][1][sb] = fraction[ch][2][sb] = 0.0f;
                }
            }
            for (int j = 0; j < 3; ++j) {
                if (single >= 0) {
                    clip += synth.synthMono(mp, fraction[single][j], 0, pcmSample, pcmPoint);
                    continue;
                }
                Mp3ProcessedBytes pcmPointCopy = new Mp3ProcessedBytes();
                pcmPointCopy.byteCount = pcmPoint.byteCount;
                clip += synth.synth(mp, fraction[0][j], 0, 0, pcmSample, pcmPointCopy);
                clip += synth.synth(mp, fraction[1][j], 0, 1, pcmSample, pcmPoint);
            }
        }
        return clip;
    }
}

