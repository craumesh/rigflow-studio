package com.ownProject.rigflow.editor.lib.mp3;

import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.lang.reflect.Array;

public final class SerializedFieldDictionary {
    private float[] v1;
    private float[] v2;
    private float[] actualV;
    private int actualWritePos;
    float[] samples;
    private int channel;
    private float scaleFactor;
    private float[] pcmOut = new float[32];
    private static final float COS1_64 = (float)(1.0 / (2.0 * Math.cos(0.04908738521234052)));
    private static final float COS3_64 = (float)(1.0 / (2.0 * Math.cos(0.14726215563702155)));
    private static final float COS5_64 = (float)(1.0 / (2.0 * Math.cos(0.2454369260617026)));
    private static final float COS7_64 = (float)(1.0 / (2.0 * Math.cos(0.3436116964863836)));
    private static final float COS9_64 = (float)(1.0 / (2.0 * Math.cos(0.44178646691106466)));
    private static final float COS11_64 = (float)(1.0 / (2.0 * Math.cos(0.5399612373357456)));
    private static final float COS13_64 = (float)(1.0 / (2.0 * Math.cos(0.6381360077604268)));
    private static final float COS15_64 = (float)(1.0 / (2.0 * Math.cos(0.7363107781851077)));
    private static final float COS17_64 = (float)(1.0 / (2.0 * Math.cos(0.8344855486097889)));
    private static final float COS19_64 = (float)(1.0 / (2.0 * Math.cos(0.9326603190344698)));
    private static final float COS21_64 = (float)(1.0 / (2.0 * Math.cos(1.030835089459151)));
    private static final float COS23_64 = (float)(1.0 / (2.0 * Math.cos(1.1290098598838318)));
    private static final float COS25_64 = (float)(1.0 / (2.0 * Math.cos(1.227184630308513)));
    private static final float COS27_64 = (float)(1.0 / (2.0 * Math.cos(1.325359400733194)));
    private static final float COS29_64 = (float)(1.0 / (2.0 * Math.cos(1.423534171157875)));
    private static final float COS31_64 = (float)(1.0 / (2.0 * Math.cos(1.521708941582556)));
    private static final float COS1_32 = (float)(1.0 / (2.0 * Math.cos(0.09817477042468103)));
    private static final float COS3_32 = (float)(1.0 / (2.0 * Math.cos(0.2945243112740431)));
    private static final float COS5_32 = (float)(1.0 / (2.0 * Math.cos(0.4908738521234052)));
    private static final float COS7_32 = (float)(1.0 / (2.0 * Math.cos(0.6872233929727672)));
    private static final float COS9_32 = (float)(1.0 / (2.0 * Math.cos(0.8835729338221293)));
    private static final float COS11_32 = (float)(1.0 / (2.0 * Math.cos(1.0799224746714913)));
    private static final float COS13_32 = (float)(1.0 / (2.0 * Math.cos(1.2762720155208536)));
    private static final float COS15_32 = (float)(1.0 / (2.0 * Math.cos(1.4726215563702154)));
    private static final float COS1_16 = (float)(1.0 / (2.0 * Math.cos(0.19634954084936207)));
    private static final float COS3_16 = (float)(1.0 / (2.0 * Math.cos(0.5890486225480862)));
    private static final float COS5_16 = (float)(1.0 / (2.0 * Math.cos(0.9817477042468103)));
    private static final float COS7_16 = (float)(1.0 / (2.0 * Math.cos(1.3744467859455345)));
    private static final float COS1_8 = (float)(1.0 / (2.0 * Math.cos(0.39269908169872414)));
    private static final float COS3_8 = (float)(1.0 / (2.0 * Math.cos(1.1780972450961724)));
    private static final float COS1_4 = (float)(1.0 / (2.0 * Math.cos(0.7853981633974483)));
    private static float[] synthesisWindow = null;
    private static float[][] synthesisWindowRows = null;

    public SerializedFieldDictionary(int channelNumber, float factor, float[] equalizer) {
        if (synthesisWindow == null) {
            synthesisWindow = SerializedFieldDictionary.loadSynthesisWindow();
            synthesisWindowRows = SerializedFieldDictionary.splitIntoRows(synthesisWindow, 16);
        }
        this.v1 = new float[512];
        this.v2 = new float[512];
        this.samples = new float[32];
        this.channel = channelNumber;
        this.scaleFactor = factor;
        this.reset();
    }

    private void reset() {
        int i;
        for (i = 0; i < 512; ++i) {
            this.v2[i] = 0.0f;
            this.v1[i] = 0.0f;
        }
        for (i = 0; i < 32; ++i) {
            this.samples[i] = 0.0f;
        }
        this.actualV = this.v1;
        this.actualWritePos = 15;
    }

    public void inputSamples(float[] newSamples) {
        for (int j = 31; j >= 0; --j) {
            this.samples[j] = newSamples[j];
        }
    }

    private void computeNewV() {
        float[] input = this.samples;
        float s0 = this.samples[0];
        float s1 = input[1];
        float s2 = input[2];
        float s3 = input[3];
        float s4 = input[4];
        float s5 = input[5];
        float s6 = input[6];
        float s7 = input[7];
        float s8 = input[8];
        float s9 = input[9];
        float s10 = input[10];
        float s11 = input[11];
        float s12 = input[12];
        float s13 = input[13];
        float s14 = input[14];
        float s15 = input[15];
        float s16 = input[16];
        float s17 = input[17];
        float s18 = input[18];
        float s19 = input[19];
        float s20 = input[20];
        float s21 = input[21];
        float s22 = input[22];
        float s23 = input[23];
        float s24 = input[24];
        float s25 = input[25];
        float s26 = input[26];
        float s27 = input[27];
        float s28 = input[28];
        float s29 = input[29];
        float s30 = input[30];
        float s31 = input[31];
        float p0 = s0 + s31;
        float p1 = s1 + s30;
        float p2 = s2 + s29;
        float p3 = s3 + s28;
        float p4 = s4 + s27;
        float p5 = s5 + s26;
        float p6 = s6 + s25;
        float p7 = s7 + s24;
        float p8 = s8 + s23;
        float p9 = s9 + s22;
        float p10 = s10 + s21;
        float p11 = s11 + s20;
        float p12 = s12 + s19;
        float p13 = s13 + s18;
        float p14 = s14 + s17;
        float p15 = s15 + s16;
        float pp0 = p0 + p15;
        float pp1 = p1 + p14;
        float pp2 = p2 + p13;
        float pp3 = p3 + p12;
        float pp4 = p4 + p11;
        float pp5 = p5 + p10;
        float pp6 = p6 + p9;
        float pp7 = p7 + p8;
        float pp8 = (p0 - p15) * COS1_32;
        float pp9 = (p1 - p14) * COS3_32;
        float pp10 = (p2 - p13) * COS5_32;
        float pp11 = (p3 - p12) * COS7_32;
        float pp12 = (p4 - p11) * COS9_32;
        float pp13 = (p5 - p10) * COS11_32;
        float pp14 = (p6 - p9) * COS13_32;
        float pp15 = (p7 - p8) * COS15_32;
        p0 = pp0 + pp7;
        p1 = pp1 + pp6;
        p2 = pp2 + pp5;
        p3 = pp3 + pp4;
        p4 = (pp0 - pp7) * COS1_16;
        p5 = (pp1 - pp6) * COS3_16;
        p6 = (pp2 - pp5) * COS5_16;
        p7 = (pp3 - pp4) * COS7_16;
        p8 = pp8 + pp15;
        p9 = pp9 + pp14;
        p10 = pp10 + pp13;
        p11 = pp11 + pp12;
        p12 = (pp8 - pp15) * COS1_16;
        p13 = (pp9 - pp14) * COS3_16;
        p14 = (pp10 - pp13) * COS5_16;
        p15 = (pp11 - pp12) * COS7_16;
        pp0 = p0 + p3;
        pp1 = p1 + p2;
        pp2 = (p0 - p3) * COS1_8;
        pp3 = (p1 - p2) * COS3_8;
        pp4 = p4 + p7;
        pp5 = p5 + p6;
        pp6 = (p4 - p7) * COS1_8;
        pp7 = (p5 - p6) * COS3_8;
        pp8 = p8 + p11;
        pp9 = p9 + p10;
        pp10 = (p8 - p11) * COS1_8;
        pp11 = (p9 - p10) * COS3_8;
        pp12 = p12 + p15;
        pp13 = p13 + p14;
        pp14 = (p12 - p15) * COS1_8;
        pp15 = (p13 - p14) * COS3_8;
        p0 = pp0 + pp1;
        p1 = (pp0 - pp1) * COS1_4;
        p2 = pp2 + pp3;
        p3 = (pp2 - pp3) * COS1_4;
        p4 = pp4 + pp5;
        p5 = (pp4 - pp5) * COS1_4;
        p6 = pp6 + pp7;
        p7 = (pp6 - pp7) * COS1_4;
        p8 = pp8 + pp9;
        p9 = (pp8 - pp9) * COS1_4;
        p10 = pp10 + pp11;
        p11 = (pp10 - pp11) * COS1_4;
        p12 = pp12 + pp13;
        p13 = (pp12 - pp13) * COS1_4;
        p14 = pp14 + pp15;
        p15 = (pp14 - pp15) * COS1_4;
        float newV12 = p7;
        float newV4 = newV12 + p5;
        float newV19 = -newV4 - p6;
        float newV27 = -p6 - p7 - p4;
        float newV14 = p15;
        float newV10 = newV14 + p11;
        float newV6 = newV10 + p13;
        float newV2 = p15 + p13 + p9;
        float newV17 = -newV2 - p14;
        float partialSum = -p14 - p15 - p10 - p11;
        float newV21 = partialSum - p13;
        float newV29 = -p14 - p15 - p12 - p8;
        float newV25 = partialSum - p12;
        float newV31 = -p0;
        float newV0 = p1;
        float newV8 = p3;
        float newV23 = -newV8 - p2;
        p0 = (s0 - s31) * COS1_64;
        p1 = (s1 - s30) * COS3_64;
        p2 = (s2 - s29) * COS5_64;
        p3 = (s3 - s28) * COS7_64;
        p4 = (s4 - s27) * COS9_64;
        p5 = (s5 - s26) * COS11_64;
        p6 = (s6 - s25) * COS13_64;
        p7 = (s7 - s24) * COS15_64;
        p8 = (s8 - s23) * COS17_64;
        p9 = (s9 - s22) * COS19_64;
        p10 = (s10 - s21) * COS21_64;
        p11 = (s11 - s20) * COS23_64;
        p12 = (s12 - s19) * COS25_64;
        p13 = (s13 - s18) * COS27_64;
        p14 = (s14 - s17) * COS29_64;
        p15 = (s15 - s16) * COS31_64;
        pp0 = p0 + p15;
        pp1 = p1 + p14;
        pp2 = p2 + p13;
        pp3 = p3 + p12;
        pp4 = p4 + p11;
        pp5 = p5 + p10;
        pp6 = p6 + p9;
        pp7 = p7 + p8;
        pp8 = (p0 - p15) * COS1_32;
        pp9 = (p1 - p14) * COS3_32;
        pp10 = (p2 - p13) * COS5_32;
        pp11 = (p3 - p12) * COS7_32;
        pp12 = (p4 - p11) * COS9_32;
        pp13 = (p5 - p10) * COS11_32;
        pp14 = (p6 - p9) * COS13_32;
        pp15 = (p7 - p8) * COS15_32;
        p0 = pp0 + pp7;
        p1 = pp1 + pp6;
        p2 = pp2 + pp5;
        p3 = pp3 + pp4;
        p4 = (pp0 - pp7) * COS1_16;
        p5 = (pp1 - pp6) * COS3_16;
        p6 = (pp2 - pp5) * COS5_16;
        p7 = (pp3 - pp4) * COS7_16;
        p8 = pp8 + pp15;
        p9 = pp9 + pp14;
        p10 = pp10 + pp13;
        p11 = pp11 + pp12;
        p12 = (pp8 - pp15) * COS1_16;
        p13 = (pp9 - pp14) * COS3_16;
        p14 = (pp10 - pp13) * COS5_16;
        p15 = (pp11 - pp12) * COS7_16;
        pp0 = p0 + p3;
        pp1 = p1 + p2;
        pp2 = (p0 - p3) * COS1_8;
        pp3 = (p1 - p2) * COS3_8;
        pp4 = p4 + p7;
        pp5 = p5 + p6;
        pp6 = (p4 - p7) * COS1_8;
        pp7 = (p5 - p6) * COS3_8;
        pp8 = p8 + p11;
        pp9 = p9 + p10;
        pp10 = (p8 - p11) * COS1_8;
        pp11 = (p9 - p10) * COS3_8;
        pp12 = p12 + p15;
        pp13 = p13 + p14;
        pp14 = (p12 - p15) * COS1_8;
        pp15 = (p13 - p14) * COS3_8;
        p0 = pp0 + pp1;
        p1 = (pp0 - pp1) * COS1_4;
        p2 = pp2 + pp3;
        p3 = (pp2 - pp3) * COS1_4;
        p4 = pp4 + pp5;
        p5 = (pp4 - pp5) * COS1_4;
        p6 = pp6 + pp7;
        p7 = (pp6 - pp7) * COS1_4;
        p8 = pp8 + pp9;
        p9 = (pp8 - pp9) * COS1_4;
        p10 = pp10 + pp11;
        p11 = (pp10 - pp11) * COS1_4;
        p12 = pp12 + pp13;
        p13 = (pp12 - pp13) * COS1_4;
        p14 = pp14 + pp15;
        s7 = p15 = (pp14 - pp15) * COS1_4;
        s6 = p15 + p7;
        s5 = s6 + p11;
        s2 = s5 + p5 + p13;
        s4 = p15 + p11 + p3;
        s3 = s4 + p13;
        partialSum = p13 + p15 + p9;
        s0 = partialSum + p1;
        s8 = -s0 - p14;
        s1 = partialSum + p5 + p7;
        s9 = -s1 - p6 - p14;
        partialSum = -p10 - p11 - p14 - p15;
        s11 = partialSum - p13 - p2 - p3;
        s10 = partialSum - p13 - p5 - p6 - p7;
        s12 = partialSum - p12 - p2 - p3;
        float secondSum = p4 + p6 + p7;
        s13 = partialSum - p12 - secondSum;
        partialSum = -p8 - p12 - p14 - p15;
        s15 = partialSum - p0;
        s14 = partialSum - secondSum;
        float[] dest = this.actualV;
        int pos = this.actualWritePos;
        dest[pos + 0] = newV0;
        dest[pos + 16] = s0;
        dest[pos + 32] = newV2;
        dest[pos + 48] = s1;
        dest[pos + 64] = newV4;
        dest[pos + 80] = s2;
        dest[pos + 96] = newV6;
        dest[pos + 112] = s3;
        dest[pos + 128] = newV8;
        dest[pos + 144] = s4;
        dest[pos + 160] = newV10;
        dest[pos + 176] = s5;
        dest[pos + 192] = newV12;
        dest[pos + 208] = s6;
        dest[pos + 224] = newV14;
        dest[pos + 240] = s7;
        dest[pos + 256] = 0.0f;
        dest[pos + 272] = -s7;
        dest[pos + 288] = -newV14;
        dest[pos + 304] = -s6;
        dest[pos + 320] = -newV12;
        dest[pos + 336] = -s5;
        dest[pos + 352] = -newV10;
        dest[pos + 368] = -s4;
        dest[pos + 384] = -newV8;
        dest[pos + 400] = -s3;
        dest[pos + 416] = -newV6;
        dest[pos + 432] = -s2;
        dest[pos + 448] = -newV4;
        dest[pos + 464] = -s1;
        dest[pos + 480] = -newV2;
        dest[pos + 496] = -s0;
        float[] otherV = this.actualV == this.v1 ? this.v2 : this.v1;
        dest = otherV;
        otherV[pos + 0] = -newV0;
        dest[pos + 16] = s8;
        dest[pos + 32] = newV17;
        dest[pos + 48] = s9;
        dest[pos + 64] = newV19;
        dest[pos + 80] = s10;
        dest[pos + 96] = newV21;
        dest[pos + 112] = s11;
        dest[pos + 128] = newV23;
        dest[pos + 144] = s12;
        dest[pos + 160] = newV25;
        dest[pos + 176] = s13;
        dest[pos + 192] = newV27;
        dest[pos + 208] = s14;
        dest[pos + 224] = newV29;
        dest[pos + 240] = s15;
        dest[pos + 256] = newV31;
        dest[pos + 272] = s15;
        dest[pos + 288] = newV29;
        dest[pos + 304] = s14;
        dest[pos + 320] = newV27;
        dest[pos + 336] = s13;
        dest[pos + 352] = newV25;
        dest[pos + 368] = s12;
        dest[pos + 384] = newV23;
        dest[pos + 400] = s11;
        dest[pos + 416] = newV21;
        dest[pos + 432] = s10;
        dest[pos + 448] = newV19;
        dest[pos + 464] = s9;
        dest[pos + 480] = newV17;
        dest[pos + 496] = s8;
    }

    private void computePcmSamples(Mp3PcmSampleBuffer buffer) {
        float[] vp = this.actualV;
        float[] pcm = this.pcmOut;
        switch (this.actualWritePos) {
            case 0:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 0] * window[0] + vp[offset + 15] * window[1] + vp[offset + 14] * window[2] + vp[offset + 13] * window[3] + vp[offset + 12] * window[4] + vp[offset + 11] * window[5] + vp[offset + 10] * window[6] + vp[offset + 9] * window[7] + vp[offset + 8] * window[8] + vp[offset + 7] * window[9] + vp[offset + 6] * window[10] + vp[offset + 5] * window[11] + vp[offset + 4] * window[12] + vp[offset + 3] * window[13] + vp[offset + 2] * window[14] + vp[offset + 1] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 1:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 1] * window[0] + vp[offset + 0] * window[1] + vp[offset + 15] * window[2] + vp[offset + 14] * window[3] + vp[offset + 13] * window[4] + vp[offset + 12] * window[5] + vp[offset + 11] * window[6] + vp[offset + 10] * window[7] + vp[offset + 9] * window[8] + vp[offset + 8] * window[9] + vp[offset + 7] * window[10] + vp[offset + 6] * window[11] + vp[offset + 5] * window[12] + vp[offset + 4] * window[13] + vp[offset + 3] * window[14] + vp[offset + 2] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 2:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 2] * window[0] + vp[offset + 1] * window[1] + vp[offset + 0] * window[2] + vp[offset + 15] * window[3] + vp[offset + 14] * window[4] + vp[offset + 13] * window[5] + vp[offset + 12] * window[6] + vp[offset + 11] * window[7] + vp[offset + 10] * window[8] + vp[offset + 9] * window[9] + vp[offset + 8] * window[10] + vp[offset + 7] * window[11] + vp[offset + 6] * window[12] + vp[offset + 5] * window[13] + vp[offset + 4] * window[14] + vp[offset + 3] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 3:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 3] * window[0] + vp[offset + 2] * window[1] + vp[offset + 1] * window[2] + vp[offset + 0] * window[3] + vp[offset + 15] * window[4] + vp[offset + 14] * window[5] + vp[offset + 13] * window[6] + vp[offset + 12] * window[7] + vp[offset + 11] * window[8] + vp[offset + 10] * window[9] + vp[offset + 9] * window[10] + vp[offset + 8] * window[11] + vp[offset + 7] * window[12] + vp[offset + 6] * window[13] + vp[offset + 5] * window[14] + vp[offset + 4] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 4:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 4] * window[0] + vp[offset + 3] * window[1] + vp[offset + 2] * window[2] + vp[offset + 1] * window[3] + vp[offset + 0] * window[4] + vp[offset + 15] * window[5] + vp[offset + 14] * window[6] + vp[offset + 13] * window[7] + vp[offset + 12] * window[8] + vp[offset + 11] * window[9] + vp[offset + 10] * window[10] + vp[offset + 9] * window[11] + vp[offset + 8] * window[12] + vp[offset + 7] * window[13] + vp[offset + 6] * window[14] + vp[offset + 5] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 5:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 5] * window[0] + vp[offset + 4] * window[1] + vp[offset + 3] * window[2] + vp[offset + 2] * window[3] + vp[offset + 1] * window[4] + vp[offset + 0] * window[5] + vp[offset + 15] * window[6] + vp[offset + 14] * window[7] + vp[offset + 13] * window[8] + vp[offset + 12] * window[9] + vp[offset + 11] * window[10] + vp[offset + 10] * window[11] + vp[offset + 9] * window[12] + vp[offset + 8] * window[13] + vp[offset + 7] * window[14] + vp[offset + 6] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 6:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 6] * window[0] + vp[offset + 5] * window[1] + vp[offset + 4] * window[2] + vp[offset + 3] * window[3] + vp[offset + 2] * window[4] + vp[offset + 1] * window[5] + vp[offset + 0] * window[6] + vp[offset + 15] * window[7] + vp[offset + 14] * window[8] + vp[offset + 13] * window[9] + vp[offset + 12] * window[10] + vp[offset + 11] * window[11] + vp[offset + 10] * window[12] + vp[offset + 9] * window[13] + vp[offset + 8] * window[14] + vp[offset + 7] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 7:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 7] * window[0] + vp[offset + 6] * window[1] + vp[offset + 5] * window[2] + vp[offset + 4] * window[3] + vp[offset + 3] * window[4] + vp[offset + 2] * window[5] + vp[offset + 1] * window[6] + vp[offset + 0] * window[7] + vp[offset + 15] * window[8] + vp[offset + 14] * window[9] + vp[offset + 13] * window[10] + vp[offset + 12] * window[11] + vp[offset + 11] * window[12] + vp[offset + 10] * window[13] + vp[offset + 9] * window[14] + vp[offset + 8] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 8:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 8] * window[0] + vp[offset + 7] * window[1] + vp[offset + 6] * window[2] + vp[offset + 5] * window[3] + vp[offset + 4] * window[4] + vp[offset + 3] * window[5] + vp[offset + 2] * window[6] + vp[offset + 1] * window[7] + vp[offset + 0] * window[8] + vp[offset + 15] * window[9] + vp[offset + 14] * window[10] + vp[offset + 13] * window[11] + vp[offset + 12] * window[12] + vp[offset + 11] * window[13] + vp[offset + 10] * window[14] + vp[offset + 9] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 9:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 9] * window[0] + vp[offset + 8] * window[1] + vp[offset + 7] * window[2] + vp[offset + 6] * window[3] + vp[offset + 5] * window[4] + vp[offset + 4] * window[5] + vp[offset + 3] * window[6] + vp[offset + 2] * window[7] + vp[offset + 1] * window[8] + vp[offset + 0] * window[9] + vp[offset + 15] * window[10] + vp[offset + 14] * window[11] + vp[offset + 13] * window[12] + vp[offset + 12] * window[13] + vp[offset + 11] * window[14] + vp[offset + 10] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 10:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 10] * window[0] + vp[offset + 9] * window[1] + vp[offset + 8] * window[2] + vp[offset + 7] * window[3] + vp[offset + 6] * window[4] + vp[offset + 5] * window[5] + vp[offset + 4] * window[6] + vp[offset + 3] * window[7] + vp[offset + 2] * window[8] + vp[offset + 1] * window[9] + vp[offset + 0] * window[10] + vp[offset + 15] * window[11] + vp[offset + 14] * window[12] + vp[offset + 13] * window[13] + vp[offset + 12] * window[14] + vp[offset + 11] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 11:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 11] * window[0] + vp[offset + 10] * window[1] + vp[offset + 9] * window[2] + vp[offset + 8] * window[3] + vp[offset + 7] * window[4] + vp[offset + 6] * window[5] + vp[offset + 5] * window[6] + vp[offset + 4] * window[7] + vp[offset + 3] * window[8] + vp[offset + 2] * window[9] + vp[offset + 1] * window[10] + vp[offset + 0] * window[11] + vp[offset + 15] * window[12] + vp[offset + 14] * window[13] + vp[offset + 13] * window[14] + vp[offset + 12] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 12:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 12] * window[0] + vp[offset + 11] * window[1] + vp[offset + 10] * window[2] + vp[offset + 9] * window[3] + vp[offset + 8] * window[4] + vp[offset + 7] * window[5] + vp[offset + 6] * window[6] + vp[offset + 5] * window[7] + vp[offset + 4] * window[8] + vp[offset + 3] * window[9] + vp[offset + 2] * window[10] + vp[offset + 1] * window[11] + vp[offset + 0] * window[12] + vp[offset + 15] * window[13] + vp[offset + 14] * window[14] + vp[offset + 13] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 13:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 13] * window[0] + vp[offset + 12] * window[1] + vp[offset + 11] * window[2] + vp[offset + 10] * window[3] + vp[offset + 9] * window[4] + vp[offset + 8] * window[5] + vp[offset + 7] * window[6] + vp[offset + 6] * window[7] + vp[offset + 5] * window[8] + vp[offset + 4] * window[9] + vp[offset + 3] * window[10] + vp[offset + 2] * window[11] + vp[offset + 1] * window[12] + vp[offset + 0] * window[13] + vp[offset + 15] * window[14] + vp[offset + 14] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 14:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 14] * window[0] + vp[offset + 13] * window[1] + vp[offset + 12] * window[2] + vp[offset + 11] * window[3] + vp[offset + 10] * window[4] + vp[offset + 9] * window[5] + vp[offset + 8] * window[6] + vp[offset + 7] * window[7] + vp[offset + 6] * window[8] + vp[offset + 5] * window[9] + vp[offset + 4] * window[10] + vp[offset + 3] * window[11] + vp[offset + 2] * window[12] + vp[offset + 1] * window[13] + vp[offset + 0] * window[14] + vp[offset + 15] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
            case 15:
                for (int index = 0, offset = 0; index < 32; ++index) {
                    float[] window = synthesisWindowRows[index];
                    pcm[index] = (vp[offset + 15] * window[0] + vp[offset + 14] * window[1] + vp[offset + 13] * window[2] + vp[offset + 12] * window[3] + vp[offset + 11] * window[4] + vp[offset + 10] * window[5] + vp[offset + 9] * window[6] + vp[offset + 8] * window[7] + vp[offset + 7] * window[8] + vp[offset + 6] * window[9] + vp[offset + 5] * window[10] + vp[offset + 4] * window[11] + vp[offset + 3] * window[12] + vp[offset + 2] * window[13] + vp[offset + 1] * window[14] + vp[offset + 0] * window[15]) * this.scaleFactor;
                    offset += 16;
                }
                break;
        }
        if (buffer != null) {
            if (buffer.replayGainScale != null) {
                for (int index = 0; index < 32; ++index) {
                    buffer.append(this.channel, buffer.clip(pcm[index] * buffer.replayGainScale));
                }
            } else {
                for (int index = 0; index < 32; ++index) {
                    buffer.append(this.channel, buffer.clip(pcm[index]));
                }
            }
        }
    }

    public void calculatePcmSamples(Mp3PcmSampleBuffer buffer) {
        this.computeNewV();
        this.computePcmSamples(buffer);
        this.actualWritePos = this.actualWritePos + 1 & 0xF;
        this.actualV = this.actualV == this.v1 ? this.v2 : this.v1;
        for (int j = 0; j < 32; ++j) {
            this.samples[j] = 0.0f;
        }
    }

    private static float[] loadSynthesisWindow() {
        try {
            InputStream resourceAsStream = SerializedFieldDictionary.class.getResourceAsStream("/sfd.ser");
            Object value = SerializedFieldDictionary.readSerializedObject(resourceAsStream);
            Class<?> arrayType = value.getClass();
            if (!arrayType.isArray()) {
                throw new InvalidObjectException("object is not an array");
            }
            if (arrayType.getComponentType() != Float.TYPE) {
                throw new InvalidObjectException("unexpected array component type");
            }
            if (Array.getLength(value) != 512) {
                throw new InvalidObjectException("array length mismatch");
            }
            return (float[])value;
        }
        catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static Object readSerializedObject(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            throw new NullPointerException("in");
        }
        ObjectInputStream objectInputStream = new ObjectInputStream(inputStream);
        try {
            return objectInputStream.readObject();
        }
        catch (ClassNotFoundException e) {
            throw new InvalidClassException(e.toString());
        }
    }

    private static float[][] splitIntoRows(float[] array, int rowLength) {
        int rowCount = array.length / rowLength;
        float[][] rows = new float[rowCount][];
        for (int j = 0; j < rowCount; ++j) {
            int start = j * rowLength;
            int length = rowLength;
            if (start + length > array.length) {
                length = array.length - start;
            }
            if (length < 0) {
                length = 0;
            }
            float[] row = new float[length];
            for (int k = 0; k < length; ++k) {
                row[k] = array[start + k];
            }
            rows[j] = row;
        }
        return rows;
    }
}

