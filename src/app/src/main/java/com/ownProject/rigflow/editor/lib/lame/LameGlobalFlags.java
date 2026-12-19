package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.lib.mp3.Mp3ChannelMode;

public final class LameGlobalFlags {
    public long classId;
    public int numSamples;
    public float scale;
    public boolean analysis;
    public boolean writeVbrTag;
    public boolean decodeOnly;
    public boolean forceMs;
    public boolean freeFormat;
    public boolean decodeOnTheFly;
    public float compressionRatio;
    public int copyright;
    public int original;
    public int extension;
    public int emphasis;
    public boolean errorProtection;
    public boolean disableReservoir;
    public int quantComp;
    public int quantCompShort;
    public boolean experimentalY;
    public int experimentalZ;
    public int expNspsytune;
    public int preset;
    public float vbrQualityFraction;
    public int vbrMeanBitrateKbps;
    public int vbrMinBitrateKbps;
    public int vbrMaxBitrateKbps;
    public int vbrHardMin;
    public int lowpassFreq;
    public int highpassFreq;
    public int lowpassWidth;
    public int highpassWidth;
    public float maskingAdjust;
    public float maskingAdjustShort;
    public boolean noAth;
    public int athType;
    public float athCurve;
    public float athLower;
    public int athaaType;
    public int athaaLoudApprox;
    public float athaaSensitivity;
    public int shortBlocks;
    public Boolean useTemporal;
    public float interChRatio;
    public float msFix;
    public boolean tune;
    public float tuneValueA;
    public int encoderPadding;
    public int frameNum;
    public int lameAllocatedGfp;
    public LameInternalFlags internalFlags;
    public int numChannels;
    public int inSampleRate;
    int outSampleRate;
    int quality;
    Mp3ChannelMode mp3ChannelMode = Mp3ChannelMode.STEREO;
    boolean findReplayGain;
    public boolean writeId3TagAutomatic;
    int bitrate;
    int vbrMode;
    int vbrQuality;
    int version;
    int encoderDelay;
    public int frameSize;

    public int getInSampleRate() {
        return this.inSampleRate;
    }

    public int getOutSampleRate() {
        return this.outSampleRate;
    }

    public void setOutSampleRate(int sampleRate) {
        this.outSampleRate = sampleRate;
    }

    public int getQuality() {
        return this.quality;
    }

    public void setQuality(int newQuality) {
        this.quality = newQuality;
    }

    public Mp3ChannelMode getMode() {
        return this.mp3ChannelMode;
    }

    public void setMode(Mp3ChannelMode mode) {
        this.mp3ChannelMode = mode;
    }

    public void setFindReplayGain(boolean enabled) {
        this.findReplayGain = enabled;
    }

    public int getBitrate() {
        return this.bitrate;
    }

    public void setBitrate(int kbps) {
        this.bitrate = kbps;
    }

    public int getVbrMode() {
        return this.vbrMode;
    }

    public void setVbrMode(int mode) {
        this.vbrMode = mode;
    }

    public int getVbrQuality() {
        return this.vbrQuality;
    }

    public int getVersion() {
        return this.version;
    }
}

