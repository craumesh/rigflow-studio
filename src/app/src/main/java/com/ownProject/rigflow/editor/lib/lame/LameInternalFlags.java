package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.lib.mp3.Mp3FrameAnalyzerData;
import com.ownProject.rigflow.editor.lib.mp3.Mp3MpglibState;

public final class LameInternalFlags {
    public LameHeaderBuffer[] headers = new LameHeaderBuffer[256];
    public long classId;
    public int iterationInitDone;
    public int modeGranules;
    public int channelsIn;
    public int channelsOut;
    public double resampleRatio;
    public int mfSamplesToEncode;
    public int mfSize;
    public int vbrMinBitrateIndex;
    public int vbrMaxBitrateIndex;
    public int bitrateIndex;
    public int sampleRateIndex;
    public int modeExt;
    public float lowpass1;
    public float lowpass2;
    public float highpass1;
    public float highpass2;
    public int noiseShaping;
    public int noiseShapingAmp;
    public int substepShaping;
    public int psymodel;
    public int noiseShapingStop;
    public int subblockGain;
    public int useBestHuffman;
    public int fullOuterLoop;
    public LameSideInfo sideInfo = new LameSideInfo();
    public int fracSpF;
    public int slotLag;
    public LameId3TagSpec tagSpec;
    public int[] oldValue = new int[2];
    public int[] currentStep = new int[2];
    public float maskingLower;
    public int[] bvScf = new int[576];
    public boolean sfb21Extra;
    public int sideInfoLength;
    public float[] ampFilter = new float[32];
    public int headerReadIndex;
    public int headerWriteIndex;
    public LameScaleFactorBands scaleFactorBands = new LameScaleFactorBands();
    public float[] minvalLong = new float[64];
    public float[] minvalShort = new float[64];
    public float[][] nbLong1 = new float[4][64];
    public float[][] nbLong2 = new float[4][64];
    public float[][] nbShort1 = new float[4][64];
    public float[][] nbShort2 = new float[4][64];
    public float[] s3Short;
    public float[] s3Long;
    public float decay;
    public LamePsyXmin[] maskingThresholds = new LamePsyXmin[4];
    public LamePsyXmin[] energies = new LamePsyXmin[4];
    public float[] loudnessSqSave = new float[2];
    public float[] mldLong = new float[22];
    public float[] mldShort = new float[13];
    public int[] bmLong = new int[22];
    public int[] boLong = new int[22];
    public int[] bmShort = new int[13];
    public int[] boShort = new int[13];
    public int npartLong;
    public int npartShort;
    public int[][] s3IndLong = new int[64][2];
    public int[][] s3IndShort = new int[64][2];
    public int[] numlinesShort = new int[64];
    public int[] numlinesLong = new int[64];
    public float[] rnumlinesLong = new float[64];
    public float[] mldCbLong = new float[64];
    public float[] mldCbShort = new float[64];
    public float msEnerRatioOld;
    public int[] blockTypeOld = new int[2];
    public LameNsPsyState nsPsy = new LameNsPsyState();
    public LameVbrSeekInfo vbrSeekTable = new LameVbrSeekInfo();
    public LameAthData ath;
    public LamePsyAdjust psyAdjust;
    public boolean decodeOnTheFly = true;
    public boolean findReplayGain = true;
    public boolean findPeakSample = true;
    public float peakSample;
    public int radioGain;
    public int audiophileGain;
    public LameReplayGain replayGainData;
    public int noclipGainChange;
    public float noclipScale;
    public int[][] bitrateStereoModeHist = new int[16][5];
    public int[][] bitrateBlockTypeHist = new int[16][6];
    public Mp3FrameAnalyzerData plottingData;
    public Mp3MpglibState decoderState;
    public LameIterationLoop iterationLoop;

    public LameInternalFlags() {
        int i;
        for (i = 0; i < this.energies.length; ++i) {
            this.energies[i] = new LamePsyXmin();
        }
        for (i = 0; i < this.maskingThresholds.length; ++i) {
            this.maskingThresholds[i] = new LamePsyXmin();
        }
        for (i = 0; i < this.headers.length; ++i) {
            this.headers[i] = new LameHeaderBuffer();
        }
    }

    public static final class LameVbrSeekInfo {
        int sum;
        int seen;
        int want;
        int pos;
        int size;
        int[] bag;
        int vbrFrameCount;
        int bytesWritten;
        int totalFrameSize;
    }
}
