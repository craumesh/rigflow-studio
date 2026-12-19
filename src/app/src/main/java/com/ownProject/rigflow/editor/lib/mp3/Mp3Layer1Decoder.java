package com.ownProject.rigflow.editor.lib.mp3;

public class Mp3Layer1Decoder {
    private Mp3MpglibCommon common;
    private Mp3MpglibSynth synth;

    public Mp3Layer1Decoder(Mp3MpglibCommon commonTables, Mp3MpglibSynth synthesizer) {
        this.common = commonTables;
        this.synth = synthesizer;
    }

    private void stepTwo(Mp3MpglibState mp, float[][] fraction, int[] balloc, int[] scaleIndex, Mp3FrameParams frame) {
        int[] samples = new int[64];
        int ballocPos = 0;
        int scalePos = 0;
        assert (frame.channels == 1 || frame.channels == 2);
        if (frame.channels == 2) {
            int jsbound = frame.jointStereoBound;
            int leftPos = 0;
            int rightPos = 0;
            ballocPos = 0;
            int samplePos = 0;
            int sb;
            int bits;
            for (sb = 0; sb < jsbound; ++sb) {
                bits = balloc[ballocPos++];
                if (bits != 0) {
                    samples[samplePos++] = this.common.getBits(mp, bits + 1);
                }
                bits = balloc[ballocPos++];
                if (bits == 0) continue;
                samples[samplePos++] = this.common.getBits(mp, bits + 1);
            }
            for (sb = jsbound; sb < 32; ++sb) {
                bits = balloc[ballocPos++];
                if (bits == 0) continue;
                samples[samplePos++] = this.common.getBits(mp, bits + 1);
            }
            ballocPos = 0;
            samplePos = 0;
            for (sb = 0; sb < jsbound; ++sb) {
                bits = balloc[ballocPos++];
                fraction[0][leftPos++] = bits != 0 ? ((-1 << bits) + samples[samplePos++] + 1) * this.common.muls[bits + 1][scaleIndex[scalePos++]] : 0.0f;
                bits = balloc[ballocPos++];
                fraction[1][rightPos++] = bits != 0 ? ((-1 << bits) + samples[samplePos++] + 1) * this.common.muls[bits + 1][scaleIndex[scalePos++]] : 0.0f;
            }
            for (sb = jsbound; sb < 32; ++sb) {
                bits = balloc[ballocPos++];
                if (bits != 0) {
                    float sample = (-1 << bits) + samples[samplePos++] + 1;
                    fraction[0][leftPos++] = sample * this.common.muls[bits + 1][scaleIndex[scalePos++]];
                    fraction[1][rightPos++] = sample * this.common.muls[bits + 1][scaleIndex[scalePos++]];
                    continue;
                }
                int leftIndex = leftPos++;
                fraction[1][rightPos++] = 0.0f;
                fraction[0][leftIndex] = 0.0f;
            }
            for (sb = frame.downSampleSubbandLimit; sb < 32; ++sb) {
                fraction[1][sb] = 0.0f;
                fraction[0][sb] = 0.0f;
            }
        } else {
            int monoPos = 0;
            ballocPos = 0;
            int monoSamplePos = 0;
            int monoSb;
            int monoBits;
            for (monoSb = 0; monoSb < 32; ++monoSb) {
                monoBits = balloc[ballocPos++];
                if (monoBits == 0) continue;
                samples[monoSamplePos++] = this.common.getBits(mp, monoBits + 1);
            }
            ballocPos = 0;
            monoSamplePos = 0;
            for (monoSb = 0; monoSb < 32; ++monoSb) {
                monoBits = balloc[ballocPos++];
                fraction[0][monoPos++] = monoBits != 0 ? ((-1 << monoBits) + samples[monoSamplePos++] + 1) * this.common.muls[monoBits + 1][scaleIndex[scalePos++]] : 0.0f;
            }
            for (monoSb = frame.downSampleSubbandLimit; monoSb < 32; ++monoSb) {
                fraction[0][monoSb] = 0.0f;
            }
        }
    }

    public final int decodeLayer1(Mp3MpglibState mp, float[] pcmSample, Mp3ProcessedBytes pcmPoint) {
        int clip = 0;
        int[] balloc = new int[64];
        int[] scaleIndex = new int[64];
        float[][] fraction = new float[2][32];
        Mp3FrameParams frame = mp.frame;
        int stereo = frame.channels;
        int single = frame.singleChannel;
        frame.jointStereoBound = frame.mode == 1 ? (frame.modeExtension << 2) + 4 : 32;
        if (stereo == 1 || single == 3) {
            single = 0;
        }
        int ballocPos = 0;
        int scalePos = 0;
        assert (frame.channels == 1 || frame.channels == 2);
        int sb;
        if (frame.channels == 2) {
            int stepJsbound = frame.jointStereoBound;
            for (sb = 0; sb < stepJsbound; ++sb) {
                balloc[ballocPos++] = this.common.getBits(mp, 4);
                balloc[ballocPos++] = this.common.getBits(mp, 4);
            }
            for (sb = stepJsbound; sb < 32; ++sb) {
                balloc[ballocPos++] = this.common.getBits(mp, 4);
            }
            ballocPos = 0;
            for (sb = 0; sb < stepJsbound; ++sb) {
                int ballocIndex = ballocPos;
                int ballocValue = balloc[ballocIndex];
                balloc[ballocIndex] = ballocValue + 1;
                if (ballocValue != 0) {
                    scaleIndex[scalePos++] = this.common.getBits(mp, 6);
                }
                if (balloc[ballocPos++] == 0) continue;
                scaleIndex[scalePos++] = this.common.getBits(mp, 6);
            }
            for (sb = stepJsbound; sb < 32; ++sb) {
                if (balloc[ballocPos++] == 0) continue;
                scaleIndex[scalePos++] = this.common.getBits(mp, 6);
                scaleIndex[scalePos++] = this.common.getBits(mp, 6);
            }
        } else {
            for (sb = 0; sb < 32; ++sb) {
                balloc[ballocPos++] = this.common.getBits(mp, 4);
            }
            ballocPos = 0;
            for (sb = 0; sb < 32; ++sb) {
                if (balloc[ballocPos++] == 0) continue;
                scaleIndex[scalePos++] = this.common.getBits(mp, 6);
            }
        }
        for (int j = 0; j < 12; ++j) {
            this.stepTwo(mp, fraction, balloc, scaleIndex, frame);
            if (single >= 0) {
                clip += this.synth.synth1to1Mono(mp, fraction[single], 0, pcmSample, pcmPoint);
                continue;
            }
            Mp3ProcessedBytes mp3ProcessedBytes = new Mp3ProcessedBytes();
            mp3ProcessedBytes.byteCount = pcmPoint.byteCount;
            clip += this.synth.synth1to1(mp, fraction[0], 0, 0, pcmSample, mp3ProcessedBytes);
            clip += this.synth.synth1to1(mp, fraction[1], 0, 1, pcmSample, pcmPoint);
        }
        return clip;
    }
}

