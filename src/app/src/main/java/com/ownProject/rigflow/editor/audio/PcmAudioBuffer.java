package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.utils.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import org.lwjgl.openal.AL10;

public final class PcmAudioBuffer {
    public final int sampleRate;
    public final int samplesPerPeak;
    public final ByteBuffer leftData;
    public final ByteBuffer rightData;
    int leftBufferId;
    int rightBufferId;
    private IntBuffer bufferIds;
    public final float[] peaks;
    public String path;

    public PcmAudioBuffer(int rate, ByteBuffer left, ByteBuffer right) {
        this.sampleRate = rate;
        this.leftData = left;
        this.rightData = right;
        this.bufferIds = BufferUtils.newIntBuffer(right != null ? 2 : 1);
        ShortBuffer shortBuffer = left.asShortBuffer();
        int sampleCount = shortBuffer.limit();
        this.samplesPerPeak = Math.min(Math.min(1024, sampleCount), sampleCount / 768);
        this.peaks = new float[sampleCount / this.samplesPerPeak];
        float[] peakValues = this.peaks;
        int bucketSize = this.samplesPerPeak;
        short[] samples = new short[bucketSize];
        int maxPeak = this.computePeaks(shortBuffer, bucketSize, samples, peakValues, 0);
        if (right != null) {
            maxPeak = this.computePeaks(right.asShortBuffer(), bucketSize, samples, peakValues, maxPeak);
        }
        float scale = 1.0f / maxPeak;
        for (int i = 0; i < peakValues.length; ++i) {
            peakValues[i] *= scale;
        }
    }

    private int computePeaks(ShortBuffer shortBuffer, int bucketSize, short[] samples, float[] peakValues, int maxPeak) {
        int peakCount = peakValues.length;
        for (int j = 0; j < peakCount; ++j) {
            int readCount = Math.min(bucketSize, shortBuffer.remaining());
            shortBuffer.get(samples, 0, readCount);
            int bucketMax = 0;
            for (int k = 0; k < readCount; ++k) {
                if (samples[k] > bucketMax) {
                    bucketMax = samples[k];
                }
            }
            peakValues[j] = Math.max(peakValues[j], bucketMax);
            if (bucketMax > maxPeak) {
                maxPeak = bucketMax;
            }
        }
        return maxPeak;
    }

     void createBuffers() {
        AudioManager.clearAlError();
        this.leftBufferId = AL10.alGenBuffers();
        AudioManager.checkAlError();
        this.bufferIds.put(0, this.leftBufferId);
        AL10.alBufferData(this.leftBufferId, AL10.AL_FORMAT_MONO16, this.leftData, this.sampleRate);
        AudioManager.checkAlError();
        if (this.isStereo()) {
            this.rightBufferId = AL10.alGenBuffers();
            AudioManager.checkAlError();
            this.bufferIds.put(1, this.rightBufferId);
            AL10.alBufferData(this.rightBufferId, AL10.AL_FORMAT_MONO16, this.rightData, this.sampleRate);
            AudioManager.checkAlError();
        }
    }

    public void deleteBuffers() {
        AL10.alDeleteBuffers(this.bufferIds);
        AudioManager.checkAlError();
    }

    public float getDuration() {
        return (float)(this.leftData.limit() / 2) / (float)this.sampleRate;
    }

    public boolean isStereo() {
        return this.rightData != null;
    }
}

