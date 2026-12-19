package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3MpglibSynth {
    private Mp3SynthesisTables tables = new Mp3SynthesisTables();
    private Mp3Dct64 dct64 = new Mp3Dct64();

    private int writeSample(float sum, int clip, float[] samples, int pos) {
        if (sum > 32767.0) {
            samples[pos] = 32767.0f;
            ++clip;
        } else if (sum < -32768.0) {
            samples[pos] = -32768.0f;
            ++clip;
        } else {
            samples[pos] = (int)(sum > 0.0f ? sum + 0.5 : sum - 0.5);
        }
        return clip;
    }

     int synth1to1Mono(Mp3MpglibState mp, float[] bandPtr, int bandPos, float[] out, Mp3ProcessedBytes pnt) {
        float[] monoSamples = new float[64];
        int clip = this.synth1to1(mp, bandPtr, bandPos, 0, monoSamples, new Mp3ProcessedBytes());
        for (int j = 0; j < monoSamples.length; j += 2) {
            out[pnt.byteCount++] = monoSamples[j];
        }
        return clip;
    }

     int synth1to1(Mp3MpglibState mp, float[] bandPtr, int bandPos, int channel, float[] out, Mp3ProcessedBytes pnt) {
        int clip = 0;
        if (0 == channel) {
            --mp.synthBo;
            mp.synthBo &= 0xF;
        } else {
            ++pnt.byteCount;
        }
        float[] dctOut;
        int bufferOffset;
        float[] buffer;
        if ((mp.synthBo & 1) != 0) {
            buffer = mp.synthBuffs[channel][0];
            bufferOffset = mp.synthBo;
            dctOut = new float[64];
            this.dct64.dct64(mp.synthBuffs[channel][1], mp.synthBo + 1 & 0xF, mp.synthBuffs[channel][0], mp.synthBo, dctOut, 32, bandPtr, bandPos, this.tables.pnts);
        } else {
            buffer = mp.synthBuffs[channel][1];
            bufferOffset = mp.synthBo + 1;
            dctOut = new float[64];
            this.dct64.dct64(mp.synthBuffs[channel][0], mp.synthBo, mp.synthBuffs[channel][1], mp.synthBo + 1, dctOut, 32, bandPtr, bandPos, this.tables.pnts);
        }
        int window = 16 - bufferOffset;
        int bufferPos = 0;
        int blockCount = 16;
        while (blockCount != 0) {
            float sum = this.tables.decwin[window] * buffer[bufferPos];
            sum -= this.tables.decwin[window + 1] * buffer[bufferPos + 1];
            sum += this.tables.decwin[window + 2] * buffer[bufferPos + 2];
            sum -= this.tables.decwin[window + 3] * buffer[bufferPos + 3];
            sum += this.tables.decwin[window + 4] * buffer[bufferPos + 4];
            sum -= this.tables.decwin[window + 5] * buffer[bufferPos + 5];
            sum += this.tables.decwin[window + 6] * buffer[bufferPos + 6];
            sum -= this.tables.decwin[window + 7] * buffer[bufferPos + 7];
            sum += this.tables.decwin[window + 8] * buffer[bufferPos + 8];
            sum -= this.tables.decwin[window + 9] * buffer[bufferPos + 9];
            sum += this.tables.decwin[window + 10] * buffer[bufferPos + 10];
            sum -= this.tables.decwin[window + 11] * buffer[bufferPos + 11];
            sum += this.tables.decwin[window + 12] * buffer[bufferPos + 12];
            sum -= this.tables.decwin[window + 13] * buffer[bufferPos + 13];
            sum += this.tables.decwin[window + 14] * buffer[bufferPos + 14];
            clip = this.writeSample(sum -= this.tables.decwin[window + 15] * buffer[bufferPos + 15], clip, out, pnt.byteCount);
            --blockCount;
            bufferPos += 16;
            window += 32;
            pnt.byteCount += 2;
        }
        float midSum = this.tables.decwin[window] * buffer[bufferPos];
        midSum += this.tables.decwin[window + 2] * buffer[bufferPos + 2];
        midSum += this.tables.decwin[window + 4] * buffer[bufferPos + 4];
        midSum += this.tables.decwin[window + 6] * buffer[bufferPos + 6];
        midSum += this.tables.decwin[window + 8] * buffer[bufferPos + 8];
        midSum += this.tables.decwin[window + 10] * buffer[bufferPos + 10];
        midSum += this.tables.decwin[window + 12] * buffer[bufferPos + 12];
        clip = this.writeSample(midSum += this.tables.decwin[window + 14] * buffer[bufferPos + 14], clip, out, pnt.byteCount);
        bufferPos -= 16;
        window -= 32;
        pnt.byteCount += 2;
        window += bufferOffset << 1;
        int tailCount = 15;
        while (tailCount != 0) {
            float tailSum = -this.tables.decwin[window - 1] * buffer[bufferPos];
            tailSum -= this.tables.decwin[window - 2] * buffer[bufferPos + 1];
            tailSum -= this.tables.decwin[window - 3] * buffer[bufferPos + 2];
            tailSum -= this.tables.decwin[window - 4] * buffer[bufferPos + 3];
            tailSum -= this.tables.decwin[window - 5] * buffer[bufferPos + 4];
            tailSum -= this.tables.decwin[window - 6] * buffer[bufferPos + 5];
            tailSum -= this.tables.decwin[window - 7] * buffer[bufferPos + 6];
            tailSum -= this.tables.decwin[window - 8] * buffer[bufferPos + 7];
            tailSum -= this.tables.decwin[window - 9] * buffer[bufferPos + 8];
            tailSum -= this.tables.decwin[window - 10] * buffer[bufferPos + 9];
            tailSum -= this.tables.decwin[window - 11] * buffer[bufferPos + 10];
            tailSum -= this.tables.decwin[window - 12] * buffer[bufferPos + 11];
            tailSum -= this.tables.decwin[window - 13] * buffer[bufferPos + 12];
            tailSum -= this.tables.decwin[window - 14] * buffer[bufferPos + 13];
            tailSum -= this.tables.decwin[window - 15] * buffer[bufferPos + 14];
            clip = this.writeSample(tailSum -= this.tables.decwin[window] * buffer[bufferPos + 15], clip, out, pnt.byteCount);
            --tailCount;
            bufferPos -= 16;
            window -= 32;
            pnt.byteCount += 2;
        }
        if (channel == 1) {
            --pnt.byteCount;
        }
        return clip;
    }
}

