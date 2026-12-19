package com.ownProject.rigflow.editor.lib.mp3;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class Mp3Layer3Decoder {
    private static final int[][] slen = new int[][]{{0, 0, 0, 0, 3, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4}, {0, 1, 2, 3, 0, 1, 2, 3, 1, 2, 3, 1, 2, 3, 2, 3}};
    private static final int[][][] stab = new int[][][]{new int[][]{{6, 5, 5, 5}, {6, 5, 7, 3}, {11, 10, 0, 0}, {7, 7, 7, 0}, {6, 6, 6, 3}, {8, 8, 5, 0}}, new int[][]{{9, 9, 9, 9}, {9, 9, 12, 6}, {18, 18, 0, 0}, {12, 12, 12, 0}, {12, 9, 9, 6}, {15, 12, 9, 0}}, new int[][]{{6, 9, 9, 9}, {6, 9, 12, 6}, {15, 18, 0, 0}, {6, 15, 12, 0}, {6, 12, 9, 6}, {6, 18, 9, 0}}};
    private static final int[] pretab1 = new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 3, 3, 3, 2, 0};
    private static final int[] pretab2 = new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    private static Mp3SfBandInfo[] bandInfos = new Mp3SfBandInfo[]{new Mp3SfBandInfo(new short[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 52, 62, 74, 90, 110, 134, 162, 196, 238, 288, 342, 418, 576}, new short[]{4, 4, 4, 4, 4, 4, 6, 6, 8, 8, 10, 12, 16, 20, 24, 28, 34, 42, 50, 54, 76, 158}, new short[]{0, 12, 24, 36, 48, 66, 90, 120, 156, 198, 252, 318, 408, 576}, new short[]{4, 4, 4, 4, 6, 8, 10, 12, 14, 18, 22, 30, 56}), new Mp3SfBandInfo(new short[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 42, 50, 60, 72, 88, 106, 128, 156, 190, 230, 276, 330, 384, 576}, new short[]{4, 4, 4, 4, 4, 4, 6, 6, 6, 8, 10, 12, 16, 18, 22, 28, 34, 40, 46, 54, 54, 192}, new short[]{0, 12, 24, 36, 48, 66, 84, 114, 150, 192, 240, 300, 378, 576}, new short[]{4, 4, 4, 4, 6, 6, 10, 12, 14, 16, 20, 26, 66}), new Mp3SfBandInfo(new short[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 54, 66, 82, 102, 126, 156, 194, 240, 296, 364, 448, 550, 576}, new short[]{4, 4, 4, 4, 4, 4, 6, 6, 8, 10, 12, 16, 20, 24, 30, 38, 46, 56, 68, 84, 102, 26}, new short[]{0, 12, 24, 36, 48, 66, 90, 126, 174, 234, 312, 414, 540, 576}, new short[]{4, 4, 4, 4, 6, 8, 12, 16, 20, 26, 34, 42, 12}), new Mp3SfBandInfo(new short[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new short[]{6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 20, 24, 28, 32, 38, 46, 52, 60, 68, 58, 54}, new short[]{0, 12, 24, 36, 54, 72, 96, 126, 168, 222, 300, 396, 522, 576}, new short[]{4, 4, 4, 6, 6, 8, 10, 14, 18, 26, 32, 42, 18}), new Mp3SfBandInfo(new short[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 114, 136, 162, 194, 232, 278, 332, 394, 464, 540, 576}, new short[]{6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 18, 22, 26, 32, 38, 46, 54, 62, 70, 76, 36}, new short[]{0, 12, 24, 36, 54, 78, 108, 144, 186, 240, 312, 408, 540, 576}, new short[]{4, 4, 4, 6, 8, 10, 12, 14, 18, 24, 32, 44, 12}), new Mp3SfBandInfo(new short[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new short[]{6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 20, 24, 28, 32, 38, 46, 52, 60, 68, 58, 54}, new short[]{0, 12, 24, 36, 54, 78, 108, 144, 186, 240, 312, 402, 522, 576}, new short[]{4, 4, 4, 6, 8, 10, 12, 14, 18, 24, 30, 40, 18}), new Mp3SfBandInfo(new short[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new short[]{6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 20, 24, 28, 32, 38, 46, 52, 60, 68, 58, 54}, new short[]{0, 12, 24, 36, 54, 78, 108, 144, 186, 240, 312, 402, 522, 576}, new short[]{4, 4, 4, 6, 8, 10, 12, 14, 18, 24, 30, 40, 18}), new Mp3SfBandInfo(new short[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576}, new short[]{6, 6, 6, 6, 6, 6, 8, 10, 12, 14, 16, 20, 24, 28, 32, 38, 46, 52, 60, 68, 58, 54}, new short[]{0, 12, 24, 36, 54, 78, 108, 144, 186, 240, 312, 402, 522, 576}, new short[]{4, 4, 4, 6, 8, 10, 12, 14, 18, 24, 30, 40, 18}), new Mp3SfBandInfo(new short[]{0, 12, 24, 36, 48, 60, 72, 88, 108, 132, 160, 192, 232, 280, 336, 400, 476, 566, 568, 570, 572, 574, 576}, new short[]{12, 12, 12, 12, 12, 12, 16, 20, 24, 28, 32, 40, 48, 56, 64, 76, 90, 2, 2, 2, 2, 2}, new short[]{0, 24, 48, 72, 108, 156, 216, 288, 372, 480, 486, 492, 498, 576}, new short[]{8, 8, 8, 12, 16, 20, 24, 28, 36, 2, 2, 2, 26})};
    private static double[] aliasCoefficients = new double[]{-0.6, -0.535, -0.33, -0.185, -0.095, -0.041, -0.0142, -0.0037};
    private static int[] winLengths = new int[]{36, 36, 12, 36};
    private Mp3MpglibCommon common;
    private float[] isPow = new float[8207];
    private float[] aaCa = new float[8];
    private float[] aaCs = new float[8];
    private float[][] cos1 = new float[12][6];
    private float[][] win = new float[4][36];
    private float[][] win1 = new float[4][36];
    private float[] gainPow2 = new float[378];
    private float[] cos9 = new float[9];
    private float cos6A;
    private float cos6B;
    private float[] tfCos36 = new float[9];
    private float[] tfCos12 = new float[3];
    private int[][] longLimit = new int[9][23];
    private int[][] shortLimit = new int[9][14];
    private int[][] mapBuf0 = new int[9][152];
    private int[][] mapBuf1 = new int[9][156];
    private int[][] mapBuf2 = new int[9][44];
    private int[][][] map = new int[9][3][];
    private int[][] mapEnd = new int[9][3];
    private int[] nSlen2 = new int[512];
    private int[] iSlen2 = new int[256];
    private float[] tan1 = new float[16];
    private float[] tan2 = new float[16];
    private float[] tan1Ms = new float[16];
    private float[] tan2Ms = new float[16];
    private float[][] pow1 = new float[2][16];
    private float[][] pow2 = new float[2][16];
    private float[][] pow1Ms = new float[2][16];
    private float[][] pow2Ms = new float[2][16];
    private Mp3SideInfo sideInfo = new Mp3SideInfo();
    private float[][] hybridIn = new float[2][576];
    private float[][] hybridOut = new float[2][576];

    public Mp3Layer3Decoder(Mp3MpglibCommon commonModule) {
        this.common = commonModule;
    }

    private int get1Bit(Mp3MpglibState state) {
        int bit = (state.wordPointer[state.wordPointerPos] & 0xFF) << state.bitIndex;
        ++state.bitIndex;
        state.wordPointerPos += state.bitIndex >> 3;
        state.bitIndex &= 7;
        return (bit &= 0xFF) >> 7;
    }

    public void initLayer3(int downSampleSbLimit) {
        int i;
        for (i = -256; i < 122; ++i) {
            this.gainPow2[i + 256] = (float)Math.pow(2.0, -0.25 * (i + 210));
        }
        i = 0;
        while (i < 8207) {
            int base = i++;
            this.isPow[base] = (float)Math.pow(base, 1.3333333333333333);
        }
        for (i = 0; i < 8; ++i) {
            double sq = Math.sqrt(1.0 + aliasCoefficients[i] * aliasCoefficients[i]);
            this.aaCs[i] = (float)(1.0 / sq);
            this.aaCa[i] = (float)(aliasCoefficients[i] / sq);
        }
        for (i = 0; i < 18; ++i) {
            float winLow = (float)(0.5 * Math.sin(0.04363323129985824 * (2 * i + 1)) / Math.cos(Math.PI * (2 * i + 19) / 72.0));
            this.win[1][i] = winLow;
            this.win[0][i] = winLow;
            float winHigh = (float)(0.5 * Math.sin(0.04363323129985824 * (2 * (i + 18) + 1)) / Math.cos(Math.PI * (2 * (i + 18) + 19) / 72.0));
            this.win[3][i + 18] = winHigh;
            this.win[0][i + 18] = winHigh;
        }
        for (i = 0; i < 6; ++i) {
            this.win[1][i + 18] = (float)(0.5 / Math.cos(Math.PI * (2 * (i + 18) + 19) / 72.0));
            this.win[3][i + 12] = (float)(0.5 / Math.cos(Math.PI * (2 * (i + 12) + 19) / 72.0));
            this.win[1][i + 24] = (float)(0.5 * Math.sin(0.1308996938995747 * (2 * i + 13)) / Math.cos(Math.PI * (2 * (i + 24) + 19) / 72.0));
            this.win[3][i] = 0.0f;
            this.win[1][i + 30] = 0.0f;
            this.win[3][i + 6] = (float)(0.5 * Math.sin(0.1308996938995747 * (2 * i + 1)) / Math.cos(Math.PI * (2 * (i + 6) + 19) / 72.0));
        }
        for (i = 0; i < 9; ++i) {
            this.cos9[i] = (float)Math.cos(0.17453292519943295 * i);
        }
        for (i = 0; i < 9; ++i) {
            this.tfCos36[i] = (float)(0.5 / Math.cos(Math.PI * ((i << 1) + 1) / 36.0));
        }
        for (i = 0; i < 3; ++i) {
            this.tfCos12[i] = (float)(0.5 / Math.cos(Math.PI * ((i << 1) + 1) / 12.0));
        }
        this.cos6A = (float)Math.cos(0.5235987755982988);
        this.cos6B = (float)Math.cos(1.0471975511965976);
        for (i = 0; i < 12; ++i) {
            this.win[2][i] = (float)(0.5 * Math.sin(0.1308996938995747 * (2 * i + 1)) / Math.cos(Math.PI * (2 * i + 7) / 24.0));
            for (int j = 0; j < 6; ++j) {
                this.cos1[i][j] = (float)Math.cos(0.1308996938995747 * ((2 * i + 7) * (2 * j + 1)));
            }
        }
        for (i = 0; i < 4; ++i) {
            int winIndex;
            for (winIndex = 0; winIndex < winLengths[i]; winIndex += 2) {
                this.win1[i][winIndex] = this.win[i][winIndex];
            }
            for (winIndex = 1; winIndex < winLengths[i]; winIndex += 2) {
                this.win1[i][winIndex] = -this.win[i][winIndex];
            }
        }
        int k;
        for (i = 0; i < 16; ++i) {
            double tanValue = Math.tan(i * Math.PI / 12.0);
            this.tan1[i] = (float)(tanValue / (tanValue + 1.0));
            this.tan2[i] = (float)(1.0 / (tanValue + 1.0));
            this.tan1Ms[i] = (float)(tanValue * 1.4142135623730951 / (tanValue + 1.0));
            this.tan2Ms[i] = (float)(1.4142135623730951 / (tanValue + 1.0));
            for (k = 0; k < 2; ++k) {
                double powBase = Math.pow(2.0, -0.25 * (k + 1.0));
                double powOdd = 1.0;
                double powEven = 1.0;
                if (i > 0) {
                    if ((i & 1) != 0) {
                        powOdd = Math.pow(powBase, (i + 1.0) * 0.5);
                    } else {
                        powEven = Math.pow(powBase, i * 0.5);
                    }
                }
                this.pow1[k][i] = (float)powOdd;
                this.pow2[k][i] = (float)powEven;
                this.pow1Ms[k][i] = (float)(powOdd * 1.4142135623730951);
                this.pow2Ms[k][i] = (float)(powEven * 1.4142135623730951);
            }
        }
        int mapPos;
        for (i = 0; i < 9; ++i) {
            Mp3SfBandInfo bandInfo = bandInfos[i];
            this.map[i][0] = this.mapBuf0[i];
            mapPos = 0;
            int diffIndex = 0;
            int offset = 0;
            k = 0;
            while (k < 8) {
                this.map[i][0][mapPos++] = bandInfo.longDiff[diffIndex] >> 1;
                this.map[i][0][mapPos++] = offset;
                this.map[i][0][mapPos++] = 3;
                this.map[i][0][mapPos++] = k++;
                offset += bandInfo.longDiff[diffIndex++];
            }
            diffIndex = 3;
            int width;
            for (k = 3; k < 13; ++k) {
                width = bandInfo.shortDiff[diffIndex++] >> 1;
                int mixedWindow = 0;
                while (mixedWindow < 3) {
                    this.map[i][0][mapPos++] = width;
                    this.map[i][0][mapPos++] = offset + mixedWindow;
                    this.map[i][0][mapPos++] = mixedWindow++;
                    this.map[i][0][mapPos++] = k;
                }
                offset += width * 6;
            }
            this.mapEnd[i][0] = mapPos;
            this.map[i][1] = this.mapBuf1[i];
            mapPos = 0;
            diffIndex = 0;
            offset = 0;
            for (k = 0; k < 13; ++k) {
                width = bandInfo.shortDiff[diffIndex++] >> 1;
                int shortWindow = 0;
                while (shortWindow < 3) {
                    this.map[i][1][mapPos++] = width;
                    this.map[i][1][mapPos++] = offset + shortWindow;
                    this.map[i][1][mapPos++] = shortWindow++;
                    this.map[i][1][mapPos++] = k;
                }
                offset += width * 6;
            }
            this.mapEnd[i][1] = mapPos;
            this.map[i][2] = this.mapBuf2[i];
            mapPos = 0;
            diffIndex = 0;
            k = 0;
            while (k < 22) {
                this.map[i][2][mapPos++] = bandInfo.longDiff[diffIndex++] >> 1;
                this.map[i][2][mapPos++] = k++;
            }
            this.mapEnd[i][2] = mapPos;
        }
        for (i = 0; i < 9; ++i) {
            int band;
            for (band = 0; band < 23; ++band) {
                this.longLimit[i][band] = (Mp3Layer3Decoder.bandInfos[i].longIndex[band] - 1 + 8) / 18 + 1;
                if (this.longLimit[i][band] <= downSampleSbLimit) continue;
                this.longLimit[i][band] = downSampleSbLimit;
            }
            for (band = 0; band < 14; ++band) {
                this.shortLimit[i][band] = (Mp3Layer3Decoder.bandInfos[i].shortIndex[band] - 1) / 18 + 1;
                if (this.shortLimit[i][band] <= downSampleSbLimit) continue;
                this.shortLimit[i][band] = downSampleSbLimit;
            }
        }
        for (i = 0; i < 5; ++i) {
            for (int j = 0; j < 6; ++j) {
                for (mapPos = 0; mapPos < 6; ++mapPos) {
                    k = mapPos + j * 6 + i * 36;
                    this.iSlen2[k] = i | j << 3 | mapPos << 6 | 0x3000;
                }
            }
        }
        for (i = 0; i < 4; ++i) {
            for (int j = 0; j < 4; ++j) {
                for (mapPos = 0; mapPos < 4; ++mapPos) {
                    k = mapPos + (j << 2) + (i << 4);
                    this.iSlen2[k + 180] = i | j << 3 | mapPos << 6 | 0x4000;
                }
            }
        }
        for (i = 0; i < 4; ++i) {
            for (int j = 0; j < 3; ++j) {
                mapPos = j + i * 3;
                this.iSlen2[mapPos + 244] = i | j << 3 | 0x5000;
                this.nSlen2[mapPos + 500] = i | j << 3 | 0x2000 | 0x8000;
            }
        }
        for (i = 0; i < 5; ++i) {
            for (int j = 0; j < 5; ++j) {
                for (mapPos = 0; mapPos < 4; ++mapPos) {
                    for (k = 0; k < 4; ++k) {
                        int slenIndex = k + (mapPos << 2) + (j << 4) + i * 80;
                        this.nSlen2[slenIndex] = i | j << 3 | mapPos << 6 | k << 9;
                    }
                }
            }
        }
        for (i = 0; i < 5; ++i) {
            for (int j = 0; j < 5; ++j) {
                for (mapPos = 0; mapPos < 4; ++mapPos) {
                    k = mapPos + (j << 2) + i * 20;
                    this.nSlen2[k + 400] = i | j << 3 | mapPos << 6 | 0x1000;
                }
            }
        }
    }

    private int getScaleFactorsMpeg1(Mp3MpglibState state, int[] scaleFactors, Mp3GranuleChannelInfo granule) {
        int scfPos = 0;
        int num0 = slen[0][granule.scalefacCompress];
        int num1 = slen[1][granule.scalefacCompress];
        int numBits;
        if (granule.blockType == 2) {
            int shortCount = 18;
            numBits = (num0 + num1) * 18;
            if (granule.mixedBlockFlag != 0) {
                for (shortCount = 8; shortCount != 0; --shortCount) {
                    scaleFactors[scfPos++] = this.common.readBits(state, num0);
                }
                shortCount = 9;
                numBits -= num0;
            }
            while (shortCount != 0) {
                scaleFactors[scfPos++] = this.common.readBits(state, num0);
                --shortCount;
            }
            for (shortCount = 18; shortCount != 0; --shortCount) {
                scaleFactors[scfPos++] = this.common.readBits(state, num1);
            }
            scaleFactors[scfPos++] = 0;
            scaleFactors[scfPos++] = 0;
            scaleFactors[scfPos++] = 0;
        } else {
            int scfsi = granule.scfsi;
            if (scfsi < 0) {
                int longCount;
                for (longCount = 11; longCount != 0; --longCount) {
                    scaleFactors[scfPos++] = this.common.readBits(state, num0);
                }
                for (longCount = 10; longCount != 0; --longCount) {
                    scaleFactors[scfPos++] = this.common.readBits(state, num1);
                }
                numBits = (num0 + num1) * 10 + num0;
            } else {
                numBits = 0;
                int bandCount;
                if (0 == (scfsi & 8)) {
                    for (bandCount = 6; bandCount != 0; --bandCount) {
                        scaleFactors[scfPos++] = this.common.readBits(state, num0);
                    }
                    numBits += num0 * 6;
                } else {
                    scfPos += 6;
                }
                if (0 == (scfsi & 4)) {
                    for (bandCount = 5; bandCount != 0; --bandCount) {
                        scaleFactors[scfPos++] = this.common.readBits(state, num0);
                    }
                    numBits += num0 * 5;
                } else {
                    scfPos += 5;
                }
                if (0 == (scfsi & 2)) {
                    for (bandCount = 5; bandCount != 0; --bandCount) {
                        scaleFactors[scfPos++] = this.common.readBits(state, num1);
                    }
                    numBits += num1 * 5;
                } else {
                    scfPos += 5;
                }
                if (0 == (scfsi & 1)) {
                    for (bandCount = 5; bandCount != 0; --bandCount) {
                        scaleFactors[scfPos++] = this.common.readBits(state, num1);
                    }
                    numBits += num1 * 5;
                } else {
                    scfPos += 5;
                }
            }
            scaleFactors[scfPos++] = 0;
        }
        return numBits;
    }

    private int getScaleFactorsMpeg2(Mp3MpglibState state, int[] scaleFactors, Mp3GranuleChannelInfo granule, int iStereo) {
        int scfPos = 0;
        int numBits = 0;
        int slenValue = iStereo != 0 ? this.iSlen2[granule.scalefacCompress >> 1] : this.nSlen2[granule.scalefacCompress];
        granule.preFlag = slenValue >> 15 & 1;
        int row = 0;
        if (granule.blockType == 2) {
            ++row;
            if (granule.mixedBlockFlag != 0) {
                ++row;
            }
        }
        int[] slenCounts = stab[row][slenValue >> 12 & 7];
        for (iStereo = 0; iStereo < 4; ++iStereo) {
            int num = slenValue & 7;
            slenValue >>= 3;
            int j;
            if (num != 0) {
                for (j = 0; j < slenCounts[iStereo]; ++j) {
                    int factor = this.common.readBits(state, num);
                    if (factor > 15) {
                        factor = 15;
                    }
                    scaleFactors[scfPos++] = factor;
                }
                numBits += slenCounts[iStereo] * num;
                continue;
            }
            for (j = 0; j < slenCounts[iStereo]; ++j) {
                scaleFactors[scfPos++] = 0;
            }
        }
        row = (row << 1) + 1;
        for (iStereo = 0; iStereo < row; ++iStereo) {
            scaleFactors[scfPos++] = 0;
        }
        return numBits;
    }

    private int dequantizeSample(Mp3MpglibState state, float[] xr, int[] scaleFactors, Mp3GranuleChannelInfo granule, int sfreq, int part2Bits) {
        int scfPos = 0;
        int shift = 1 + granule.scalefacScale;
        int xrPos = 0;
        int[] regionLengths = new int[3];
        int part2Remain = granule.part23Length - part2Bits;
        int region;
        for (region = 576 - xrPos >> 1; region > 0; --region) {
            xr[xrPos++] = 0.0f;
            xr[xrPos++] = 0.0f;
        }
        xrPos = 0;
        region = granule.bigValues;
        int region1 = granule.region1Start;
        int step = granule.region2Start;
        part2Bits = 288 - region >> 1;
        if (region <= region1) {
            regionLengths[0] = region;
            regionLengths[1] = 0;
            regionLengths[2] = 0;
        } else {
            regionLengths[0] = region1;
            if (region <= step) {
                regionLengths[1] = region - regionLengths[0];
                regionLengths[2] = 0;
            } else {
                regionLengths[1] = step - regionLengths[0];
                regionLengths[2] = region - step;
            }
        }
        for (region = 0; region < 3; ++region) {
            if (regionLengths[region] >= 0) continue;
            System.err.printf("hip: Bogus region length (%d)\n", regionLengths[region]);
            regionLengths[region] = 0;
        }
        int mapPos;
        int window;
        int band;
        int huffX;
        int huffY;
        int valPos;
        if (granule.blockType == 2) {
            int[] maxBand = new int[4];
            step = 0;
            band = 0;
            window = 0;
            float gain = 0.0f;
            mapPos = 0;
            int[] bandMap;
            int bandMapEnd;
            if (granule.mixedBlockFlag != 0) {
                maxBand[3] = -1;
                maxBand[2] = 2;
                maxBand[1] = 2;
                maxBand[0] = 2;
                bandMap = this.map[sfreq][0];
                mapPos = 0;
                bandMapEnd = this.mapEnd[sfreq][0];
            } else {
                maxBand[3] = -1;
                maxBand[2] = -1;
                maxBand[1] = -1;
                maxBand[0] = -1;
                bandMap = this.map[sfreq][1];
                mapPos = 0;
                bandMapEnd = this.mapEnd[sfreq][1];
            }
            int mapCount = 0;
            for (region = 0; region < 2; ++region) {
                int pairs = regionLengths[region];
                Mp3HuffmanTree[] tables = Mp3Layer3HuffmanTables.huffmanTables;
                int tableIndex = granule.tableSelect[region];
                while (pairs != 0) {
                    if (0 == mapCount) {
                        mapCount = bandMap[mapPos++];
                        xrPos = bandMap[mapPos++];
                        band = bandMap[mapPos++];
                        window = bandMap[mapPos++];
                        if (band == 3) {
                            gain = granule.pow2Gain[granule.pow2GainPos + (scaleFactors[scfPos++] << shift)];
                            step = 1;
                        } else {
                            gain = granule.fullGain[band][granule.fullGainPos[band] + (scaleFactors[scfPos++] << shift)];
                            step = 3;
                        }
                    }
                    short[] tree = tables[tableIndex].table;
                    valPos = 0;
                    while ((huffY = tree[valPos++]) < 0) {
                        if (this.get1Bit(state) != 0) {
                            valPos -= huffY;
                        }
                        --part2Remain;
                    }
                    huffX = huffY >> 4;
                    huffY &= 0xF;
                    if (huffX == 15) {
                        maxBand[band] = window;
                        part2Remain -= tables[tableIndex].linBits + 1;
                        xr[xrPos] = this.get1Bit(state) != 0 ? -this.isPow[huffX] * gain : this.isPow[huffX += this.common.getBits(state, tables[tableIndex].linBits)] * gain;
                    } else if (huffX != 0) {
                        maxBand[band] = window;
                        xr[xrPos] = this.get1Bit(state) != 0 ? -this.isPow[huffX] * gain : this.isPow[huffX] * gain;
                        --part2Remain;
                    } else {
                        xr[xrPos] = 0.0f;
                    }
                    xrPos += step;
                    if (huffY == 15) {
                        maxBand[band] = window;
                        part2Remain -= tables[tableIndex].linBits + 1;
                        xr[xrPos] = this.get1Bit(state) != 0 ? -this.isPow[huffY] * gain : this.isPow[huffY += this.common.getBits(state, tables[tableIndex].linBits)] * gain;
                    } else if (huffY != 0) {
                        maxBand[band] = window;
                        xr[xrPos] = this.get1Bit(state) != 0 ? -this.isPow[huffY] * gain : this.isPow[huffY] * gain;
                        --part2Remain;
                    } else {
                        xr[xrPos] = 0.0f;
                    }
                    xrPos += step;
                    --pairs;
                    --mapCount;
                }
            }
            while (part2Bits != 0 && part2Remain > 0) {
                Mp3HuffmanTree[] count1Tables = Mp3Layer3HuffmanTables.count1Tables;
                int count1Select = granule.count1TableSelect;
                short[] count1Tree = count1Tables[count1Select].table;
                huffX = 0;
                while ((huffY = count1Tree[huffX++]) < 0) {
                    if (--part2Remain < 0) {
                        ++part2Remain;
                        huffY = 0;
                        break;
                    }
                    if (this.get1Bit(state) == 0) continue;
                    huffX -= huffY;
                }
                for (region = 0; region < 4; ++region) {
                    if (0 == (region & 1)) {
                        if (0 == mapCount) {
                            mapCount = bandMap[mapPos++];
                            xrPos = bandMap[mapPos++];
                            band = bandMap[mapPos++];
                            window = bandMap[mapPos++];
                            if (band == 3) {
                                gain = granule.pow2Gain[granule.pow2GainPos + (scaleFactors[scfPos++] << shift)];
                                step = 1;
                            } else {
                                gain = granule.fullGain[band][granule.fullGainPos[band] + (scaleFactors[scfPos++] << shift)];
                                step = 3;
                            }
                        }
                        --mapCount;
                    }
                    if ((huffY & 8 >> region) != 0) {
                        maxBand[band] = window;
                        if (--part2Remain < 0) {
                            ++part2Remain;
                            break;
                        }
                        xr[xrPos] = this.get1Bit(state) != 0 ? -gain : gain;
                    } else {
                        xr[xrPos] = 0.0f;
                    }
                    xrPos += step;
                }
                --part2Bits;
            }
            while (mapPos < bandMapEnd) {
                if (0 == mapCount) {
                    mapCount = bandMap[mapPos++];
                    xrPos = bandMap[mapPos++];
                    step = bandMap[mapPos++] == 3 ? 1 : 3;
                    ++mapPos;
                }
                --mapCount;
                xr[xrPos] = 0.0f;
                xr[xrPos += step] = 0.0f;
                xrPos += step;
            }
            granule.maxBand[0] = maxBand[0] + 1;
            granule.maxBand[1] = maxBand[1] + 1;
            granule.maxBand[2] = maxBand[2] + 1;
            granule.maxBandLong = maxBand[3] + 1;
            int maxBandIndex = maxBand[0] > maxBand[1] ? maxBand[0] : maxBand[1];
            maxBandIndex = (maxBandIndex > maxBand[2] ? maxBandIndex : maxBand[2]) + 1;
            granule.maxB = maxBandIndex != 0 ? this.shortLimit[sfreq][maxBandIndex] : this.longLimit[sfreq][maxBand[3] + 1];
        } else {
            int[] pretab = granule.preFlag != 0 ? pretab1 : pretab2;
            region1 = 0;
            band = -1;
            window = 0;
            int[] longMap = this.map[sfreq][2];
            int longMapPos = 0;
            float longGain = 0.0f;
            mapPos = 0;
            for (step = 0; step < 3; ++step) {
                int longPairs = regionLengths[step];
                Mp3HuffmanTree[] longTables = Mp3Layer3HuffmanTables.huffmanTables;
                int longTableIndex = granule.tableSelect[step];
                while (longPairs != 0) {
                    if (0 == mapPos) {
                        mapPos = longMap[longMapPos++];
                        longGain = granule.pow2Gain[granule.pow2GainPos + (scaleFactors[scfPos++] + pretab[region1++] << shift)];
                        window = longMap[longMapPos++];
                    }
                    short[] longTree = longTables[longTableIndex].table;
                    valPos = 0;
                    while ((huffY = longTree[valPos++]) < 0) {
                        if (this.get1Bit(state) != 0) {
                            valPos -= huffY;
                        }
                        --part2Remain;
                    }
                    huffX = huffY >> 4;
                    huffY &= 0xF;
                    if (huffX == 15) {
                        band = window;
                        part2Remain -= longTables[longTableIndex].linBits + 1;
                        xr[xrPos++] = this.get1Bit(state) != 0 ? -this.isPow[huffX] * longGain : this.isPow[huffX += this.common.getBits(state, longTables[longTableIndex].linBits)] * longGain;
                    } else if (huffX != 0) {
                        band = window;
                        xr[xrPos++] = this.get1Bit(state) != 0 ? -this.isPow[huffX] * longGain : this.isPow[huffX] * longGain;
                        --part2Remain;
                    } else {
                        xr[xrPos++] = 0.0f;
                    }
                    if (huffY == 15) {
                        band = window;
                        part2Remain -= longTables[longTableIndex].linBits + 1;
                        xr[xrPos++] = this.get1Bit(state) != 0 ? -this.isPow[huffY] * longGain : this.isPow[huffY += this.common.getBits(state, longTables[longTableIndex].linBits)] * longGain;
                    } else if (huffY != 0) {
                        band = window;
                        xr[xrPos++] = this.get1Bit(state) != 0 ? -this.isPow[huffY] * longGain : this.isPow[huffY] * longGain;
                        --part2Remain;
                    } else {
                        xr[xrPos++] = 0.0f;
                    }
                    --longPairs;
                    --mapPos;
                }
            }
            while (part2Bits != 0 && part2Remain > 0) {
                Mp3HuffmanTree[] longCount1Tables = Mp3Layer3HuffmanTables.count1Tables;
                int longCount1Select = granule.count1TableSelect;
                short[] longCount1Tree = longCount1Tables[longCount1Select].table;
                huffX = 0;
                while ((huffY = longCount1Tree[huffX++]) < 0) {
                    if (--part2Remain < 0) {
                        ++part2Remain;
                        huffY = 0;
                        break;
                    }
                    if (this.get1Bit(state) == 0) continue;
                    huffX -= huffY;
                }
                for (step = 0; step < 4; ++step) {
                    if (0 == (step & 1)) {
                        if (0 == mapPos) {
                            mapPos = longMap[longMapPos++];
                            window = longMap[longMapPos++];
                            longGain = granule.pow2Gain[granule.pow2GainPos + (scaleFactors[scfPos++] + pretab[region1++] << shift)];
                        }
                        --mapPos;
                    }
                    if ((huffY & 8 >> step) != 0) {
                        band = window;
                        if (--part2Remain < 0) {
                            ++part2Remain;
                            break;
                        }
                        if (this.get1Bit(state) != 0) {
                            xr[xrPos++] = -longGain;
                            continue;
                        }
                        xr[xrPos++] = longGain;
                        continue;
                    }
                    xr[xrPos++] = 0.0f;
                }
                --part2Bits;
            }
            for (step = 576 - xrPos >> 1; step != 0; --step) {
                xr[xrPos++] = 0.0f;
                xr[xrPos++] = 0.0f;
            }
            granule.maxBandLong = band + 1;
            granule.maxB = this.longLimit[sfreq][granule.maxBandLong];
        }
        while (part2Remain > 16) {
            this.common.getBits(state, 16);
            part2Remain -= 16;
        }
        if (part2Remain > 0) {
            this.common.getBits(state, part2Remain);
        } else if (part2Remain < 0) {
            System.err.printf("hip: Can't rewind stream by %d bits!\n", -part2Remain);
            return 1;
        }
        return 0;
    }

    private void dct36(float[] inBuf, int inPos, float[] out1, int out1Pos, float[] out2, int out2Pos, float[] window, float[] tsBuf, int tsPos) {
        int pos17 = inPos + 17;
        inBuf[pos17] = inBuf[pos17] + inBuf[inPos + 16];
        int pos16 = inPos + 16;
        inBuf[pos16] = inBuf[pos16] + inBuf[inPos + 15];
        int pos15 = inPos + 15;
        inBuf[pos15] = inBuf[pos15] + inBuf[inPos + 14];
        int pos14 = inPos + 14;
        inBuf[pos14] = inBuf[pos14] + inBuf[inPos + 13];
        int pos13 = inPos + 13;
        inBuf[pos13] = inBuf[pos13] + inBuf[inPos + 12];
        int pos12 = inPos + 12;
        inBuf[pos12] = inBuf[pos12] + inBuf[inPos + 11];
        int pos11 = inPos + 11;
        inBuf[pos11] = inBuf[pos11] + inBuf[inPos + 10];
        int pos10 = inPos + 10;
        inBuf[pos10] = inBuf[pos10] + inBuf[inPos + 9];
        int pos9 = inPos + 9;
        inBuf[pos9] = inBuf[pos9] + inBuf[inPos + 8];
        int pos8 = inPos + 8;
        inBuf[pos8] = inBuf[pos8] + inBuf[inPos + 7];
        int pos7 = inPos + 7;
        inBuf[pos7] = inBuf[pos7] + inBuf[inPos + 6];
        int pos6 = inPos + 6;
        inBuf[pos6] = inBuf[pos6] + inBuf[inPos + 5];
        int pos5 = inPos + 5;
        inBuf[pos5] = inBuf[pos5] + inBuf[inPos + 4];
        int pos4 = inPos + 4;
        inBuf[pos4] = inBuf[pos4] + inBuf[inPos + 3];
        int pos3 = inPos + 3;
        inBuf[pos3] = inBuf[pos3] + inBuf[inPos + 2];
        int pos2 = inPos + 2;
        inBuf[pos2] = inBuf[pos2] + inBuf[inPos + 1];
        int pos1 = inPos + 1;
        inBuf[pos1] = inBuf[pos1] + inBuf[inPos];
        int oddPos17 = inPos + 17;
        inBuf[oddPos17] = inBuf[oddPos17] + inBuf[inPos + 15];
        int oddPos15 = inPos + 15;
        inBuf[oddPos15] = inBuf[oddPos15] + inBuf[inPos + 13];
        int oddPos13 = inPos + 13;
        inBuf[oddPos13] = inBuf[oddPos13] + inBuf[inPos + 11];
        int oddPos11 = inPos + 11;
        inBuf[oddPos11] = inBuf[oddPos11] + inBuf[inPos + 9];
        int oddPos9 = inPos + 9;
        inBuf[oddPos9] = inBuf[oddPos9] + inBuf[inPos + 7];
        int oddPos7 = inPos + 7;
        inBuf[oddPos7] = inBuf[oddPos7] + inBuf[inPos + 5];
        int oddPos5 = inPos + 5;
        inBuf[oddPos5] = inBuf[oddPos5] + inBuf[inPos + 3];
        int oddPos3 = inPos + 3;
        inBuf[oddPos3] = inBuf[oddPos3] + inBuf[inPos + 1];
        float[] cosTable = this.cos9;
        float ta33 = inBuf[inPos + 6] * cosTable[3];
        float ta66 = inBuf[inPos + 12] * cosTable[6];
        float tb33 = inBuf[inPos + 6 + 1] * cosTable[3];
        float tb66 = inBuf[inPos + 12 + 1] * cosTable[6];
        float oddA = inBuf[inPos + 2] * cosTable[1] + ta33 + inBuf[inPos + 10] * cosTable[5] + inBuf[inPos + 14] * cosTable[7];
        float oddB = inBuf[inPos + 2 + 1] * cosTable[1] + tb33 + inBuf[inPos + 10 + 1] * cosTable[5] + inBuf[inPos + 14 + 1] * cosTable[7];
        float evenA = inBuf[inPos] + inBuf[inPos + 4] * cosTable[2] + inBuf[inPos + 8] * cosTable[4] + ta66 + inBuf[inPos + 16] * cosTable[8];
        float evenB = inBuf[inPos + 1] + inBuf[inPos + 4 + 1] * cosTable[2] + inBuf[inPos + 8 + 1] * cosTable[4] + tb66 + inBuf[inPos + 16 + 1] * cosTable[8];
        float sum0 = oddA + evenA;
        float sum1 = (oddB + evenB) * this.tfCos36[0];
        float total = sum0 + sum1;
        out2[out2Pos + 9] = total * window[27];
        out2[out2Pos + 8] = total * window[26];
        tsBuf[tsPos + 256] = out1[out1Pos + 8] + (sum0 -= sum1) * window[8];
        tsBuf[tsPos + 288] = out1[out1Pos + 9] + sum0 * window[9];
        sum0 = evenA - oddA;
        sum1 = (evenB - oddB) * this.tfCos36[8];
        total = sum0 + sum1;
        out2[out2Pos + 9 + 8] = total * window[35];
        out2[out2Pos + 8 - 8] = total * window[18];
        tsBuf[tsPos] = out1[out1Pos + 8 - 8] + (sum0 -= sum1) * window[0];
        tsBuf[tsPos + 544] = out1[out1Pos + 9 + 8] + sum0 * window[17];
        oddA = (inBuf[inPos + 2] - inBuf[inPos + 10] - inBuf[inPos + 14]) * cosTable[3];
        oddB = (inBuf[inPos + 2 + 1] - inBuf[inPos + 10 + 1] - inBuf[inPos + 14 + 1]) * cosTable[3];
        evenA = (inBuf[inPos + 4] - inBuf[inPos + 8] - inBuf[inPos + 16]) * cosTable[6] - inBuf[inPos + 12] + inBuf[inPos];
        evenB = (inBuf[inPos + 4 + 1] - inBuf[inPos + 8 + 1] - inBuf[inPos + 16 + 1]) * cosTable[6] - inBuf[inPos + 12 + 1] + inBuf[inPos + 1];
        sum0 = oddA + evenA;
        sum1 = (oddB + evenB) * this.tfCos36[1];
        total = sum0 + sum1;
        out2[out2Pos + 9 + 1] = total * window[28];
        out2[out2Pos + 8 - 1] = total * window[25];
        tsBuf[tsPos + 224] = out1[out1Pos + 8 - 1] + (sum0 -= sum1) * window[7];
        tsBuf[tsPos + 320] = out1[out1Pos + 9 + 1] + sum0 * window[10];
        sum0 = evenA - oddA;
        sum1 = (evenB - oddB) * this.tfCos36[7];
        total = sum0 + sum1;
        out2[out2Pos + 9 + 7] = total * window[34];
        out2[out2Pos + 8 - 7] = total * window[19];
        tsBuf[tsPos + 32] = out1[out1Pos + 8 - 7] + (sum0 -= sum1) * window[1];
        tsBuf[tsPos + 512] = out1[out1Pos + 9 + 7] + sum0 * window[16];
        oddA = inBuf[inPos + 2] * cosTable[5] - ta33 - inBuf[inPos + 10] * cosTable[7] + inBuf[inPos + 14] * cosTable[1];
        oddB = inBuf[inPos + 2 + 1] * cosTable[5] - tb33 - inBuf[inPos + 10 + 1] * cosTable[7] + inBuf[inPos + 14 + 1] * cosTable[1];
        evenA = inBuf[inPos] - inBuf[inPos + 4] * cosTable[8] - inBuf[inPos + 8] * cosTable[2] + ta66 + inBuf[inPos + 16] * cosTable[4];
        evenB = inBuf[inPos + 1] - inBuf[inPos + 4 + 1] * cosTable[8] - inBuf[inPos + 8 + 1] * cosTable[2] + tb66 + inBuf[inPos + 16 + 1] * cosTable[4];
        sum0 = oddA + evenA;
        sum1 = (oddB + evenB) * this.tfCos36[2];
        total = sum0 + sum1;
        out2[out2Pos + 9 + 2] = total * window[29];
        out2[out2Pos + 8 - 2] = total * window[24];
        tsBuf[tsPos + 192] = out1[out1Pos + 8 - 2] + (sum0 -= sum1) * window[6];
        tsBuf[tsPos + 352] = out1[out1Pos + 9 + 2] + sum0 * window[11];
        sum0 = evenA - oddA;
        sum1 = (evenB - oddB) * this.tfCos36[6];
        total = sum0 + sum1;
        out2[out2Pos + 9 + 6] = total * window[33];
        out2[out2Pos + 8 - 6] = total * window[20];
        tsBuf[tsPos + 64] = out1[out1Pos + 8 - 6] + (sum0 -= sum1) * window[2];
        tsBuf[tsPos + 480] = out1[out1Pos + 9 + 6] + sum0 * window[15];
        oddA = inBuf[inPos + 2] * cosTable[7] - ta33 + inBuf[inPos + 10] * cosTable[1] - inBuf[inPos + 14] * cosTable[5];
        oddB = inBuf[inPos + 2 + 1] * cosTable[7] - tb33 + inBuf[inPos + 10 + 1] * cosTable[1] - inBuf[inPos + 14 + 1] * cosTable[5];
        evenA = inBuf[inPos] - inBuf[inPos + 4] * cosTable[4] + inBuf[inPos + 8] * cosTable[8] + ta66 - inBuf[inPos + 16] * cosTable[2];
        evenB = inBuf[inPos + 1] - inBuf[inPos + 4 + 1] * cosTable[4] + inBuf[inPos + 8 + 1] * cosTable[8] + tb66 - inBuf[inPos + 16 + 1] * cosTable[2];
        sum0 = oddA + evenA;
        sum1 = (oddB + evenB) * this.tfCos36[3];
        total = sum0 + sum1;
        out2[out2Pos + 9 + 3] = total * window[30];
        out2[out2Pos + 8 - 3] = total * window[23];
        tsBuf[tsPos + 160] = out1[out1Pos + 8 - 3] + (sum0 -= sum1) * window[5];
        tsBuf[tsPos + 384] = out1[out1Pos + 9 + 3] + sum0 * window[12];
        sum0 = evenA - oddA;
        sum1 = (evenB - oddB) * this.tfCos36[5];
        total = sum0 + sum1;
        out2[out2Pos + 9 + 5] = total * window[32];
        out2[out2Pos + 8 - 5] = total * window[21];
        tsBuf[tsPos + 96] = out1[out1Pos + 8 - 5] + (sum0 -= sum1) * window[3];
        tsBuf[tsPos + 448] = out1[out1Pos + 9 + 5] + sum0 * window[14];
        oddA = inBuf[inPos] - inBuf[inPos + 4] + inBuf[inPos + 8] - inBuf[inPos + 12] + inBuf[inPos + 16];
        evenA = (inBuf[inPos + 1] - inBuf[inPos + 4 + 1] + inBuf[inPos + 8 + 1] - inBuf[inPos + 12 + 1] + inBuf[inPos + 16 + 1]) * this.tfCos36[4];
        oddB = oddA + evenA;
        out2[out2Pos + 9 + 4] = oddB * window[31];
        out2[out2Pos + 8 - 4] = oddB * window[22];
        tsBuf[tsPos + 128] = out1[out1Pos + 8 - 4] + (oddA -= evenA) * window[4];
        tsBuf[tsPos + 416] = out1[out1Pos + 9 + 4] + oddA * window[13];
    }

    private void dct12(float[] inBuf, int inPos, float[] out1, int out1Pos, float[] out2, int out2Pos, float[] window, float[] tsBuf, int tsPos) {
        float[] out = out1;
        int outPos = out1Pos;
        tsBuf[tsPos] = out[outPos];
        tsBuf[tsPos + 32] = out[outPos + 1];
        tsBuf[tsPos + 64] = out[outPos + 2];
        tsBuf[tsPos + 96] = out[outPos + 3];
        tsBuf[tsPos + 128] = out[outPos + 4];
        tsBuf[tsPos + 160] = out[outPos + 5];
        float in5 = inBuf[inPos + 15];
        float in4 = inBuf[inPos + 12];
        in5 += in4;
        float in3 = inBuf[inPos + 9];
        in4 += in3;
        float in2 = inBuf[inPos + 6];
        in3 += in2;
        float in1 = inBuf[inPos + 3];
        in2 += in1;
        float in0 = inBuf[inPos];
        in5 += in3;
        in3 += (in1 += in0);
        in2 *= this.cos6A;
        in3 *= this.cos6A;
        float t1 = in0 - in4;
        float t2 = (in1 - in5) * this.tfCos12[1];
        float t0 = t1 + t2;
        tsBuf[tsPos + 512] = out[outPos + 17 - 1] + t0 * window[10];
        tsBuf[tsPos + 416] = out[outPos + 12 + 1] + t0 * window[7];
        tsBuf[tsPos + 224] = out[outPos + 6 + 1] + (t1 -= t2) * window[1];
        tsBuf[tsPos + 320] = out[outPos + 11 - 1] + t1 * window[4];
        in0 += in4 * this.cos6B;
        in4 = in0 + in2;
        in0 -= in2;
        in1 += in5 * this.cos6B;
        in5 = (in1 + in3) * this.tfCos12[0];
        in1 = (in1 - in3) * this.tfCos12[2];
        in3 = in4 + in5;
        in4 -= in5;
        in2 = in0 + in1;
        tsBuf[tsPos + 544] = out[outPos + 17] + in2 * window[11];
        tsBuf[tsPos + 384] = out[outPos + 12] + in2 * window[6];
        tsBuf[tsPos + 448] = out[outPos + 12 + 2] + in3 * window[8];
        tsBuf[tsPos + 480] = out[outPos + 17 - 2] + in3 * window[9];
        tsBuf[tsPos + 192] = out[outPos + 6] + (in0 -= in1) * window[0];
        tsBuf[tsPos + 352] = out[outPos + 11] + in0 * window[5];
        tsBuf[tsPos + 256] = out[outPos + 6 + 2] + in4 * window[2];
        tsBuf[tsPos + 288] = out[outPos + 11 - 2] + in4 * window[3];
        out = out2;
        outPos = out2Pos;
        in5 = inBuf[++inPos + 15];
        in4 = inBuf[inPos + 12];
        in5 += in4;
        in3 = inBuf[inPos + 9];
        in4 += in3;
        in2 = inBuf[inPos + 6];
        in3 += in2;
        in1 = inBuf[inPos + 3];
        in2 += in1;
        in0 = inBuf[inPos];
        in5 += in3;
        in3 += (in1 += in0);
        in2 *= this.cos6A;
        in3 *= this.cos6A;
        t1 = in0 - in4;
        t2 = (in1 - in5) * this.tfCos12[1];
        t0 = t1 + t2;
        out[outPos + 5 - 1] = t0 * window[10];
        out[outPos + 1] = t0 * window[7];
        int pos416 = tsPos + 416;
        tsBuf[pos416] = tsBuf[pos416] + (t1 -= t2) * window[1];
        int pos512 = tsPos + 512;
        tsBuf[pos512] = tsBuf[pos512] + t1 * window[4];
        in0 += in4 * this.cos6B;
        in4 = in0 + in2;
        in0 -= in2;
        in1 += in5 * this.cos6B;
        in5 = (in1 + in3) * this.tfCos12[0];
        in1 = (in1 - in3) * this.tfCos12[2];
        in3 = in4 + in5;
        in4 -= in5;
        in2 = in0 + in1;
        in0 -= in1;
        out[outPos + 5] = in2 * window[11];
        out[outPos] = in2 * window[6];
        out[outPos + 2] = in3 * window[8];
        out[outPos + 5 - 2] = in3 * window[9];
        int pos384 = tsPos + 384;
        tsBuf[pos384] = tsBuf[pos384] + in0 * window[0];
        int pos544 = tsPos + 544;
        tsBuf[pos544] = tsBuf[pos544] + in0 * window[5];
        int pos448 = tsPos + 448;
        tsBuf[pos448] = tsBuf[pos448] + in4 * window[2];
        int pos480 = tsPos + 480;
        tsBuf[pos480] = tsBuf[pos480] + in4 * window[3];
        ++inPos;
        out = out2;
        outPos = out2Pos;
        out[outPos + 17] = 0.0f;
        out[outPos + 16] = 0.0f;
        out[outPos + 15] = 0.0f;
        out[outPos + 14] = 0.0f;
        out[outPos + 13] = 0.0f;
        out[outPos + 12] = 0.0f;
        in5 = inBuf[inPos + 15];
        in4 = inBuf[inPos + 12];
        in5 += in4;
        in3 = inBuf[inPos + 9];
        in4 += in3;
        in2 = inBuf[inPos + 6];
        in3 += in2;
        in1 = inBuf[inPos + 3];
        in2 += in1;
        in0 = inBuf[inPos];
        in5 += in3;
        in3 += (in1 += in0);
        in2 *= this.cos6A;
        in3 *= this.cos6A;
        t1 = in0 - in4;
        t2 = (in1 - in5) * this.tfCos12[1];
        t0 = t1 + t2;
        out[outPos + 11 - 1] = t0 * window[10];
        out[outPos + 6 + 1] = t0 * window[7];
        int out2Pos1 = outPos + 1;
        out[out2Pos1] = out[out2Pos1] + (t1 -= t2) * window[1];
        int out2Pos4 = outPos + 5 - 1;
        out[out2Pos4] = out[out2Pos4] + t1 * window[4];
        in0 += in4 * this.cos6B;
        in4 = in0 + in2;
        in0 -= in2;
        in1 += in5 * this.cos6B;
        in5 = (in1 + in3) * this.tfCos12[0];
        in1 = (in1 - in3) * this.tfCos12[2];
        in3 = in4 + in5;
        in4 -= in5;
        in2 = in0 + in1;
        in0 -= in1;
        out[outPos + 11] = in2 * window[11];
        out[outPos + 6] = in2 * window[6];
        out[outPos + 6 + 2] = in3 * window[8];
        out[outPos + 11 - 2] = in3 * window[9];
        int out2Pos0 = outPos;
        out[out2Pos0] = out[out2Pos0] + in0 * window[0];
        int out2Pos5 = outPos + 5;
        out[out2Pos5] = out[out2Pos5] + in0 * window[5];
        int out2Pos2 = outPos + 2;
        out[out2Pos2] = out[out2Pos2] + in4 * window[2];
        int out2Pos3 = outPos + 5 - 2;
        out[out2Pos3] = out[out2Pos3] + in4 * window[3];
    }

    public int doLayer3SideInfo(Mp3MpglibState state) {
        Mp3FrameParams frame = state.frame;
        int stereo = frame.channels;
        int single = frame.singleChannel;
        int channelLimit = frame.samplingFrequency;
        if (stereo == 1) {
            single = 0;
        }
        int msStereoFlag = frame.mode == 1 ? frame.modeExtension & 2 : 0;
        int sbg;
        int i;
        int powDiff;
        Mp3MpglibState reader;
        Mp3SideInfo side;
        int msStereo;
        int sfreq;
        int ch;
        int granules;
        if (frame.lsf != 0) {
            granules = 1;
            ch = single;
            sfreq = channelLimit;
            msStereo = msStereoFlag;
            channelLimit = stereo;
            side = this.sideInfo;
            reader = state;
            powDiff = ch == 3 ? 4 : 0;
            side.mainDataBegin = this.common.getBits(reader, 8);
            side.privateBits = channelLimit == 1 ? this.get1Bit(reader) : this.common.readBits(reader, 2);
            for (ch = 0; ch < channelLimit; ++ch) {
                Mp3GranuleChannelInfo mpeg2Granule = side.channelInfos[ch].granules[0];
                side.channelInfos[ch].granules[0].part23Length = this.common.getBits(reader, 12);
                mpeg2Granule.bigValues = this.common.readBits(reader, 9);
                if (mpeg2Granule.bigValues > 288) {
                    System.err.printf("big_values too large! %d\n", mpeg2Granule.bigValues);
                    mpeg2Granule.bigValues = 288;
                }
                int qss = this.common.readBits(reader, 8);
                mpeg2Granule.pow2Gain = this.gainPow2;
                mpeg2Granule.pow2GainPos = 256 - qss + powDiff;
                if (reader.plotData != null) {
                    reader.plotData.qss[0][ch] = qss;
                }
                if (msStereo != 0) {
                    mpeg2Granule.pow2GainPos += 2;
                }
                mpeg2Granule.scalefacCompress = this.common.getBits(reader, 9);
                if (this.get1Bit(reader) != 0) {
                    mpeg2Granule.blockType = this.common.readBits(reader, 2);
                    mpeg2Granule.mixedBlockFlag = this.get1Bit(reader);
                    mpeg2Granule.tableSelect[0] = this.common.readBits(reader, 5);
                    mpeg2Granule.tableSelect[1] = this.common.readBits(reader, 5);
                    mpeg2Granule.tableSelect[2] = 0;
                    for (i = 0; i < 3; ++i) {
                        sbg = this.common.readBits(reader, 3) << 3;
                        mpeg2Granule.fullGain[i] = mpeg2Granule.pow2Gain;
                        mpeg2Granule.fullGainPos[i] = mpeg2Granule.pow2GainPos + sbg;
                        if (reader.plotData == null) continue;
                        reader.plotData.subGain[0][ch][i] = sbg / 8;
                    }
                    if (mpeg2Granule.blockType == 0) {
                        System.err.printf("Blocktype == 0 and window-switching == 1 not allowed.\n");
                    }
                    mpeg2Granule.region1Start = mpeg2Granule.blockType == 2 ? (sfreq == 8 ? 36 : 18) : (sfreq == 8 ? 54 : 27);
                    mpeg2Granule.region2Start = 288;
                } else {
                    for (i = 0; i < 3; ++i) {
                        mpeg2Granule.tableSelect[i] = this.common.readBits(reader, 5);
                    }
                    sbg = this.common.readBits(reader, 4);
                    i = this.common.readBits(reader, 3);
                    mpeg2Granule.region1Start = Mp3Layer3Decoder.bandInfos[sfreq].longIndex[sbg + 1] >> 1;
                    mpeg2Granule.region2Start = Mp3Layer3Decoder.bandInfos[sfreq].longIndex[sbg + 1 + i + 1] >> 1;
                    mpeg2Granule.blockType = 0;
                    mpeg2Granule.mixedBlockFlag = 0;
                }
                mpeg2Granule.scalefacScale = this.get1Bit(reader);
                mpeg2Granule.count1TableSelect = this.get1Bit(reader);
            }
        } else {
            granules = 2;
            ch = single;
            sfreq = channelLimit;
            msStereo = msStereoFlag;
            channelLimit = stereo;
            side = this.sideInfo;
            reader = state;
            int mpeg1PowDiff = ch == 3 ? 4 : 0;
            side.mainDataBegin = this.common.getBits(reader, 9);
            side.privateBits = channelLimit == 1 ? this.common.readBits(reader, 5) : this.common.readBits(reader, 3);
            for (ch = 0; ch < channelLimit; ++ch) {
                side.channelInfos[ch].granules[0].scfsi = -1;
                side.channelInfos[ch].granules[1].scfsi = this.common.readBits(reader, 4);
            }
            for (powDiff = 0; powDiff < 2; ++powDiff) {
                for (ch = 0; ch < channelLimit; ++ch) {
                    Mp3GranuleChannelInfo mpeg1Granule = side.channelInfos[ch].granules[powDiff];
                    side.channelInfos[ch].granules[powDiff].part23Length = this.common.getBits(reader, 12);
                    mpeg1Granule.bigValues = this.common.readBits(reader, 9);
                    if (mpeg1Granule.bigValues > 288) {
                        System.err.printf("big_values too large! %d\n", mpeg1Granule.bigValues);
                        mpeg1Granule.bigValues = 288;
                    }
                    i = this.common.readBits(reader, 8);
                    mpeg1Granule.pow2Gain = this.gainPow2;
                    mpeg1Granule.pow2GainPos = 256 - i + mpeg1PowDiff;
                    if (reader.plotData != null) {
                        reader.plotData.qss[powDiff][ch] = i;
                    }
                    if (msStereo != 0) {
                        mpeg1Granule.pow2GainPos += 2;
                    }
                    mpeg1Granule.scalefacCompress = this.common.readBits(reader, 4);
                    if (this.get1Bit(reader) != 0) {
                        mpeg1Granule.blockType = this.common.readBits(reader, 2);
                        mpeg1Granule.mixedBlockFlag = this.get1Bit(reader);
                        mpeg1Granule.tableSelect[0] = this.common.readBits(reader, 5);
                        mpeg1Granule.tableSelect[1] = this.common.readBits(reader, 5);
                        mpeg1Granule.tableSelect[2] = 0;
                        for (i = 0; i < 3; ++i) {
                            sbg = this.common.readBits(reader, 3) << 3;
                            mpeg1Granule.fullGain[i] = mpeg1Granule.pow2Gain;
                            mpeg1Granule.fullGainPos[i] = mpeg1Granule.pow2GainPos + sbg;
                            if (reader.plotData == null) continue;
                            reader.plotData.subGain[powDiff][ch][i] = sbg / 8;
                        }
                        if (mpeg1Granule.blockType == 0) {
                            System.err.printf("Blocktype == 0 and window-switching == 1 not allowed.\n");
                        }
                        mpeg1Granule.region1Start = 18;
                        mpeg1Granule.region2Start = 288;
                    } else {
                        for (i = 0; i < 3; ++i) {
                            mpeg1Granule.tableSelect[i] = this.common.readBits(reader, 5);
                        }
                        sbg = this.common.readBits(reader, 4);
                        i = this.common.readBits(reader, 3);
                        mpeg1Granule.region1Start = Mp3Layer3Decoder.bandInfos[sfreq].longIndex[sbg + 1] >> 1;
                        mpeg1Granule.region2Start = sbg + 1 + i + 1 < Mp3Layer3Decoder.bandInfos[sfreq].longIndex.length ? Mp3Layer3Decoder.bandInfos[sfreq].longIndex[sbg + 1 + i + 1] >> 1 : Mp3Layer3Decoder.bandInfos[sfreq].longDiff[sbg + 1 + i + 1 - Mp3Layer3Decoder.bandInfos[sfreq].longIndex.length] >> 1;
                        mpeg1Granule.blockType = 0;
                        mpeg1Granule.mixedBlockFlag = 0;
                    }
                    mpeg1Granule.preFlag = this.get1Bit(reader);
                    mpeg1Granule.scalefacScale = this.get1Bit(reader);
                    mpeg1Granule.count1TableSelect = this.get1Bit(reader);
                }
            }
        }
        int dataBits = 0;
        for (int j = 0; j < granules; ++j) {
            for (int k = 0; k < stereo; ++k) {
                Mp3GranuleChannelInfo granuleInfo = this.sideInfo.channelInfos[k].granules[j];
                dataBits += granuleInfo.part23Length;
            }
        }
        return dataBits - 8 * this.sideInfo.mainDataBegin;
    }

    public int doLayer3(Mp3MpglibState state, float[] pcmSample, Mp3ProcessedBytes pcmPoint, Mp3SynthFunction synth) {
        int clip = 0;
        int[][] scaleFactors = new int[2][39];
        Mp3FrameParams frame = state.frame;
        int stereo = frame.channels;
        int single = frame.singleChannel;
        int sfreq = frame.samplingFrequency;
        int backStep = this.sideInfo.mainDataBegin;
        int stepResult;
        int loopCount;
        if (state.fsizeOld < 0 && backStep > 0) {
            System.err.printf("hip: Can't step back %d bytes!\n", backStep);
            stepResult = -1;
        } else {
            byte[] prevBuffer = state.bsspace[1 - state.bsnum];
            loopCount = 512;
            state.wordPointerPos -= backStep;
            if (backStep != 0) {
                EditorGlobals.arrayCopy(prevBuffer, loopCount + state.fsizeOld - backStep, state.wordPointer, state.wordPointerPos, backStep);
            }
            state.bitIndex = 0;
            stepResult = 0;
        }
        if (stepResult == -1) {
            return 0;
        }
        int outChannels;
        if (stereo == 1) {
            outChannels = 1;
            single = 0;
        } else {
            outChannels = single >= 0 ? 1 : 2;
        }
        int msStereo;
        int iStereo;
        if (frame.mode == 1) {
            msStereo = frame.modeExtension & 2;
            iStereo = frame.modeExtension & 1;
        } else {
            msStereo = iStereo = 0;
        }
        int granules = frame.lsf != 0 ? 1 : 2;
        for (int j = 0; j < granules; ++j) {
            Mp3GranuleChannelInfo granuleInfo = this.sideInfo.channelInfos[0].granules[j];
            int part2Bits = frame.lsf != 0 ? this.getScaleFactorsMpeg2(state, scaleFactors[0], granuleInfo, 0) : this.getScaleFactorsMpeg1(state, scaleFactors[0], granuleInfo);
            if (state.plotData != null) {
                state.plotData.sfBits[j][0] = part2Bits;
                for (int k = 0; k < 39; ++k) {
                    state.plotData.sfbShort[j][0][k] = scaleFactors[0][k];
                }
            }
            if (this.dequantizeSample(state, this.hybridIn[0], scaleFactors[0], granuleInfo, sfreq, part2Bits) != 0) {
                return clip;
            }
            float[] tab2;
            int lwin;
            int xr1Pos;
            int sb;
            int isPos;
            int doLong;
            if (stereo == 2) {
                granuleInfo = this.sideInfo.channelInfos[1].granules[j];
                part2Bits = frame.lsf != 0 ? this.getScaleFactorsMpeg2(state, scaleFactors[1], granuleInfo, iStereo) : this.getScaleFactorsMpeg1(state, scaleFactors[1], granuleInfo);
                if (state.plotData != null) {
                    state.plotData.sfBits[j][1] = part2Bits;
                    for (int k = 0; k < 39; ++k) {
                        state.plotData.sfbShort[j][1][k] = scaleFactors[1][k];
                    }
                }
                if (this.dequantizeSample(state, this.hybridIn[1], scaleFactors[1], granuleInfo, sfreq, part2Bits) != 0) {
                    return clip;
                }
                if (msStereo != 0) {
                    for (int k = 0; k < 576; ++k) {
                        float left = this.hybridIn[0][k];
                        float right = this.hybridIn[1][k];
                        this.hybridIn[1][k] = left - right;
                        this.hybridIn[0][k] = left + right;
                    }
                }
                if (iStereo != 0) {
                    float[][] xrBuf = this.hybridIn;
                    int[] scaleFactorsRight = scaleFactors[1];
                    Mp3GranuleChannelInfo stereoGranule = granuleInfo;
                    loopCount = sfreq;
                    int msStereoInline = msStereo;
                    xr1Pos = frame.lsf;
                    Mp3SfBandInfo bandInfo = bandInfos[loopCount];
                    float[] tab1;
                    if (xr1Pos != 0) {
                        lwin = stereoGranule.scalefacCompress & 1;
                        if (msStereoInline != 0) {
                            tab1 = this.pow1Ms[lwin];
                            tab2 = this.pow2Ms[lwin];
                        } else {
                            tab1 = this.pow1[lwin];
                            tab2 = this.pow2[lwin];
                        }
                    } else if (msStereoInline != 0) {
                        tab1 = this.tan1Ms;
                        tab2 = this.tan2Ms;
                    } else {
                        tab1 = this.tan1;
                        tab2 = this.tan2;
                    }
                    if (stereoGranule.blockType == 2) {
                        doLong = 0;
                        if (stereoGranule.mixedBlockFlag != 0) {
                            doLong = 1;
                        }
                        float t1;
                        int idx;
                        int sfb;
                        float t2;
                        for (lwin = 0; lwin < 3; ++lwin) {
                            sfb = stereoGranule.maxBand[lwin];
                            if (sfb > 3) {
                                doLong = 0;
                            }
                            while (sfb < 12) {
                                isPos = scaleFactorsRight[sfb * 3 + lwin - stereoGranule.mixedBlockFlag];
                                if (isPos != 7) {
                                    sb = bandInfo.shortDiff[sfb];
                                    idx = bandInfo.shortIndex[sfb] + lwin;
                                    t1 = tab1[isPos];
                                    t2 = tab2[isPos];
                                    while (sb > 0) {
                                        float vShort = xrBuf[0][idx];
                                        xrBuf[0][idx] = vShort * t1;
                                        xrBuf[1][idx] = vShort * t2;
                                        --sb;
                                        idx += 3;
                                    }
                                }
                                ++sfb;
                            }
                            isPos = scaleFactorsRight[lwin + 33 - stereoGranule.mixedBlockFlag];
                            sb = bandInfo.shortDiff[12];
                            idx = bandInfo.shortIndex[12] + lwin;
                            if (isPos == 7) continue;
                            t1 = tab1[isPos];
                            t2 = tab2[isPos];
                            while (sb > 0) {
                                float vShortLast = xrBuf[0][idx];
                                xrBuf[0][idx] = vShortLast * t1;
                                xrBuf[1][idx] = vShortLast * t2;
                                --sb;
                                idx += 3;
                            }
                        }
                        if (doLong != 0) {
                            isPos = stereoGranule.maxBandLong;
                            sb = bandInfo.longIndex[isPos];
                            while (isPos < 8) {
                                idx = bandInfo.longDiff[isPos];
                                sfb = scaleFactorsRight[isPos];
                                if (sfb != 7) {
                                    t1 = tab1[sfb];
                                    t2 = tab2[sfb];
                                    while (idx > 0) {
                                        float vMixed = xrBuf[0][sb];
                                        xrBuf[0][sb] = vMixed * t1;
                                        xrBuf[1][sb] = vMixed * t2;
                                        --idx;
                                        ++sb;
                                    }
                                } else {
                                    sb += idx;
                                }
                                ++isPos;
                            }
                        }
                    } else {
                        lwin = stereoGranule.maxBandLong;
                        isPos = bandInfo.longIndex[lwin];
                        float longT1;
                        float longT2;
                        while (lwin < 21) {
                            sb = bandInfo.longDiff[lwin];
                            doLong = scaleFactorsRight[lwin];
                            if (doLong != 7) {
                                longT1 = tab1[doLong];
                                longT2 = tab2[doLong];
                                while (sb > 0) {
                                    float vLong = xrBuf[0][isPos];
                                    xrBuf[0][isPos] = vLong * longT1;
                                    xrBuf[1][isPos] = vLong * longT2;
                                    --sb;
                                    ++isPos;
                                }
                            } else {
                                isPos += sb;
                            }
                            ++lwin;
                        }
                        doLong = scaleFactorsRight[20];
                        if (doLong != 7) {
                            longT1 = tab1[doLong];
                            longT2 = tab2[doLong];
                            sb = bandInfo.longDiff[21];
                            while (sb > 0) {
                                float vLongLast = xrBuf[0][isPos];
                                xrBuf[0][isPos] = vLongLast * longT1;
                                xrBuf[1][isPos] = vLongLast * longT2;
                                --sb;
                                ++isPos;
                            }
                        }
                    }
                }
                if (msStereo != 0 || iStereo != 0 || single == 3) {
                    if (granuleInfo.maxB > this.sideInfo.channelInfos[0].granules[j].maxB) {
                        this.sideInfo.channelInfos[0].granules[j].maxB = granuleInfo.maxB;
                    } else {
                        granuleInfo.maxB = this.sideInfo.channelInfos[0].granules[j].maxB;
                    }
                }
                switch (single) {
                    case 3:
                        float[] mixLeft = this.hybridIn[0];
                        float[] mixRight = this.hybridIn[1];
                        int leftPos = 0;
                        int rightPos = 0;
                        int mixIndex = 0;
                        while (mixIndex < 18 * granuleInfo.maxB) {
                            mixLeft[leftPos] = mixLeft[leftPos] + mixRight[rightPos++];
                            ++mixIndex;
                            ++leftPos;
                        }
                        break;
                    case 1:
                        float[] copyLeft = this.hybridIn[0];
                        float[] copyRight = this.hybridIn[1];
                        int copyLeftPos = 0;
                        int copyRightPos = 0;
                        for (int k = 0; k < 18 * granuleInfo.maxB; ++k) {
                            copyLeft[copyLeftPos++] = copyRight[copyRightPos++];
                        }
                        break;
                }
            }
            if (state.plotData != null) {
                state.plotData.bitrate = Mp3MpglibCommon.tabsel123[frame.lsf][frame.layer - 1][frame.bitrateIndex];
                state.plotData.sampleFrequency = Mp3MpglibCommon.freqs[sfreq];
                state.plotData.emphasis = frame.emphasis;
                state.plotData.crc = frame.hasErrorProtection ? 1 : 0;
                state.plotData.padding = frame.padding;
                state.plotData.channels = frame.channels;
                state.plotData.jointStereo = frame.mode == 1 ? 1 : 0;
                state.plotData.msStereo = msStereo;
                state.plotData.intensityStereo = iStereo;
                state.plotData.mainDataBegin = this.sideInfo.mainDataBegin;
                int ch;
                for (ch = 0; ch < outChannels; ++ch) {
                    Mp3GranuleChannelInfo infoGranule = this.sideInfo.channelInfos[ch].granules[j];
                    state.plotData.bigValues[j][ch] = infoGranule.bigValues;
                    state.plotData.scalefacScale[j][ch] = infoGranule.scalefacScale;
                    state.plotData.mixedBlock[j][ch] = infoGranule.mixedBlockFlag;
                    state.plotData.blockType[j][ch] = infoGranule.blockType;
                    state.plotData.mainBits[j][ch] = infoGranule.part23Length;
                    state.plotData.preflag[j][ch] = infoGranule.preFlag;
                    if (j != 1) continue;
                    state.plotData.scfsi[ch] = infoGranule.scfsi;
                }
                for (ch = 0; ch < outChannels; ++ch) {
                    Mp3GranuleChannelInfo scaleGranule = this.sideInfo.channelInfos[ch].granules[j];
                    float ifqStep = state.plotData.scalefacScale[j][ch] == 0 ? 0.5f : 1.0f;
                    if (2 == scaleGranule.blockType) {
                        for (int k = 0; k < 3; ++k) {
                            int band;
                            for (band = 0; band < 12; ++band) {
                                int sfbIndex = 3 * band + k;
                                state.plotData.sfbShort[j][ch][sfbIndex] = (-ifqStep) * state.plotData.sfbShort[j][ch][sfbIndex - scaleGranule.mixedBlockFlag];
                                state.plotData.sfbShort[j][ch][sfbIndex] -= (double)(2 * state.plotData.subGain[j][ch][k]);
                            }
                            state.plotData.sfbShort[j][ch][3 * band + k] = -2 * state.plotData.subGain[j][ch][k];
                        }
                        continue;
                    }
                    for (int longSfb = 0; longSfb < 21; ++longSfb) {
                        state.plotData.sfb[j][ch][longSfb] = state.plotData.sfbShort[j][ch][longSfb];
                        if (scaleGranule.preFlag != 0) {
                            state.plotData.sfb[j][ch][longSfb] += (double)pretab1[longSfb];
                        }
                        state.plotData.sfb[j][ch][longSfb] *= (double)(-ifqStep);
                    }
                    state.plotData.sfb[j][ch][21] = 0.0;
                }
                for (ch = 0; ch < outChannels; ++ch) {
                    backStep = 0;
                    for (int k = 0; k < 32; ++k) {
                        int sample = 0;
                        while (sample < 18) {
                            state.plotData.mpg123Xr[j][ch][backStep] = this.hybridIn[ch][k * 18 + sample];
                            ++sample;
                            ++backStep;
                        }
                    }
                }
            }
            for (int k = 0; k < outChannels; ++k) {
                granuleInfo = this.sideInfo.channelInfos[k].granules[j];
                float[] xrChannel = this.hybridIn[k];
                Mp3GranuleChannelInfo aliasGranule = granuleInfo;
                if (aliasGranule.blockType != 2 || 0 != aliasGranule.mixedBlockFlag) {
                    int sbLimit;
                    if (aliasGranule.blockType == 2) {
                        sbLimit = 1;
                    } else {
                        sbLimit = aliasGranule.maxB - 1;
                    }
                    float[] xr1 = xrChannel;
                    xr1Pos = 18;
                    loopCount = sbLimit;
                    while (loopCount != 0) {
                        float[] cs = this.aaCs;
                        float[] ca = this.aaCa;
                        int caPos = 0;
                        lwin = 0;
                        isPos = xr1Pos;
                        for (int butterfly = 7; butterfly >= 0; --butterfly) {
                            float bu = xr1[--isPos];
                            float bd = xr1[xr1Pos];
                            xr1[isPos] = bu * cs[lwin] - bd * ca[caPos];
                            xr1[xr1Pos++] = bd * cs[lwin++] + bu * ca[caPos++];
                        }
                        --loopCount;
                        xr1Pos += 10;
                    }
                }
                float[] fsIn = this.hybridIn[k];
                float[] tsOut = this.hybridOut[k];
                loopCount = k;
                Mp3GranuleChannelInfo hybridGranule = granuleInfo;
                int tsPos = 0;
                float[][][] blockBuffers = state.hybridBlock;
                int[] blockIndex = state.hybridBlc;
                int subband = 0;
                int blockNum = blockIndex[loopCount];
                tab2 = blockBuffers[blockNum][loopCount];
                doLong = 0;
                blockNum = -blockNum + 1;
                float[] rawOut2 = blockBuffers[blockNum][loopCount];
                isPos = 0;
                blockIndex[loopCount] = blockNum;
                if (hybridGranule.mixedBlockFlag != 0) {
                    subband = 2;
                    this.dct36(fsIn, 0, tab2, doLong, rawOut2, isPos, this.win[0], tsOut, tsPos);
                    this.dct36(fsIn, 18, tab2, doLong + 18, rawOut2, isPos + 18, this.win1[0], tsOut, tsPos + 1);
                    doLong += 36;
                    isPos += 36;
                    tsPos += 2;
                }
                sb = hybridGranule.blockType;
                if (sb == 2) {
                    while (subband < hybridGranule.maxB) {
                        this.dct12(fsIn, subband * 18, tab2, doLong, rawOut2, isPos, this.win[2], tsOut, tsPos);
                        this.dct12(fsIn, (subband + 1) * 18, tab2, doLong + 18, rawOut2, isPos + 18, this.win1[2], tsOut, tsPos + 1);
                        subband += 2;
                        tsPos += 2;
                        doLong += 36;
                        isPos += 36;
                    }
                } else {
                    while (subband < hybridGranule.maxB) {
                        this.dct36(fsIn, subband * 18, tab2, doLong, rawOut2, isPos, this.win[sb], tsOut, tsPos);
                        this.dct36(fsIn, (subband + 1) * 18, tab2, doLong + 18, rawOut2, isPos + 18, this.win1[sb], tsOut, tsPos + 1);
                        subband += 2;
                        tsPos += 2;
                        doLong += 36;
                        isPos += 36;
                    }
                }
                while (subband < 32) {
                    for (blockNum = 0; blockNum < 18; ++blockNum) {
                        tsOut[tsPos + (blockNum << 5)] = tab2[doLong++];
                        rawOut2[isPos++] = 0.0f;
                    }
                    ++subband;
                    ++tsPos;
                }
            }
            for (int k = 0; k < 18; ++k) {
                if (single >= 0) {
                    clip += synth.synthMono(state, this.hybridOut[0], k << 5, pcmSample, pcmPoint);
                    continue;
                }
                Mp3ProcessedBytes pcmPointLeft = new Mp3ProcessedBytes();
                pcmPointLeft.byteCount = pcmPoint.byteCount;
                clip += synth.synth(state, this.hybridOut[0], k << 5, 0, pcmSample, pcmPointLeft);
                clip += synth.synth(state, this.hybridOut[1], k << 5, 1, pcmSample, pcmPoint);
            }
        }
        return clip;
    }

    static final class Mp3SfBandInfo {
        short[] longIndex = new short[23];
        short[] longDiff = new short[22];
        short[] shortIndex = new short[14];
        short[] shortDiff = new short[13];

        public Mp3SfBandInfo(short[] longIndices, short[] longDiffs, short[] shortIndices, short[] shortDiffs) {
            this.longIndex = longIndices;
            this.longDiff = longDiffs;
            this.shortIndex = shortIndices;
            this.shortDiff = shortDiffs;
        }
    }

    static final class Mp3SideInfo {
        int mainDataBegin;
        int privateBits;
        Channel[] channelInfos = new Channel[2];

        public Mp3SideInfo() {
            this.channelInfos[0] = new Channel();
            this.channelInfos[1] = new Channel();
        }

        static final class Channel {
            Mp3GranuleChannelInfo[] granules = new Mp3GranuleChannelInfo[2];

            public Channel() {
                this.granules[0] = new Mp3GranuleChannelInfo();
                this.granules[1] = new Mp3GranuleChannelInfo();
            }
        }
    }
}
