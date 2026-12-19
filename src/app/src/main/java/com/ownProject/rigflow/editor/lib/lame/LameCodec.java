package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.AudioStreamDecoder;
import com.ownProject.rigflow.editor.lib.mp3.Mp3ChannelMode;
import com.ownProject.rigflow.editor.lib.mp3.Mp3MpgLibDecoder;
import com.ownProject.rigflow.editor.lib.mp3.Mp3MpglibInterface;
import com.ownProject.rigflow.editor.lib.mp3.Mp3VbrQuantize;
import com.ownProject.rigflow.editor.lib.mp3.Mp3XingHeader;
import java.util.Arrays;

public class LameCodec {
    public LameGlobalFlags globalFlags;
    private LameGainAnalysis gainAnalysis;
    private LameBitStream bitStream;
    private LamePresets presets;
    private LameQuantizePvt quantizePvt;
    private LameQuantize quantize;
    private LamePsyModel psyModel;
    private Mp3XingHeader mp3XingHeader;
    private LameId3Tag id3Tag;
    private Mp3MpgLibDecoder mpgLib;
    private LameFrameEncoder frameEncoder;
    public AudioStreamDecoder audioStreamDecoder;
    private LameReservoir reservoir;
    private LameHuffmanBitCounter huffmanBitCounter;
    public LameParseOptions parseOptions;
    private Mp3MpgLibDecoder decoderMpgLib;
    private Mp3MpglibInterface mpglibInterface;
    private LameVersion version = new LameVersion();

    public LameCodec() {
        this.globalFlags = new LameGlobalFlags();
        this.audioStreamDecoder = new AudioStreamDecoder();
        this.gainAnalysis = new LameGainAnalysis();
        this.bitStream = new LameBitStream();
        this.presets = new LamePresets();
        this.quantizePvt = new LameQuantizePvt();
        this.quantize = new LameQuantize();
        this.mp3XingHeader = new Mp3XingHeader();
        this.id3Tag = new LameId3Tag();
        this.reservoir = new LameReservoir();
        this.huffmanBitCounter = new LameHuffmanBitCounter();
        this.parseOptions = new LameParseOptions();
        new LameStubModule();
        this.psyModel = new LamePsyModel();
        this.frameEncoder = new LameFrameEncoder();
        this.decoderMpgLib = new Mp3MpgLibDecoder();
        this.mpglibInterface = new Mp3MpglibInterface();
        Mp3XingHeader encoderVbrTag = this.mp3XingHeader;
        LameQuantizePvt encoderQuantizePvt = this.quantizePvt;
        LamePsyModel encoderPsyModel = this.psyModel;
        LameBitStream encoderBitStream = this.bitStream;
        LameFrameEncoder encoder = this.frameEncoder;
        this.frameEncoder.bitStream = encoderBitStream;
        encoder.psyModel = encoderPsyModel;
        encoder.mp3XingHeader = encoderVbrTag;
        encoder.quantizePvt = encoderQuantizePvt;
        Mp3XingHeader streamVbrTag = this.mp3XingHeader;
        Mp3MpgLibDecoder streamMpgLib = this.decoderMpgLib;
        LameGainAnalysis streamGainAnalysis = this.gainAnalysis;
        LameBitStream stream = this.bitStream;
        this.bitStream.gainAnalysis = streamGainAnalysis;
        stream.mpgLib = streamMpgLib;
        stream.mp3XingHeader = streamVbrTag;
        LameBitStream id3BitStream = this.bitStream;
        this.id3Tag.bitStream = id3BitStream;
        this.presets.lame = this;
        LameHuffmanBitCounter quantizeHuffman = this.huffmanBitCounter;
        LameQuantizePvt quantizeQuantizePvt = this.quantizePvt;
        LameReservoir quantizeReservoir = this.reservoir;
        LameBitStream quantizeBitStream = this.bitStream;
        LameQuantize module = this.quantize;
        this.quantize.bitStream = quantizeBitStream;
        module.reservoir = quantizeReservoir;
        module.quantizePvt = quantizeQuantizePvt;
        module.huffmanBitCounter = quantizeHuffman;
        Mp3VbrQuantize vbrQuantize = module.vbrQuantize;
        vbrQuantize.quantizePvt = quantizeQuantizePvt;
        vbrQuantize.huffmanBitCounter = quantizeHuffman;
        LamePsyModel pvtPsyModel = this.frameEncoder.psyModel;
        LameReservoir pvtReservoir = this.reservoir;
        LameHuffmanBitCounter pvtHuffman = this.huffmanBitCounter;
        LameQuantizePvt pvtTarget = this.quantizePvt;
        this.quantizePvt.huffmanBitCounter = pvtHuffman;
        pvtTarget.reservoir = pvtReservoir;
        pvtTarget.psyModel = pvtPsyModel;
        LameBitStream reservoirBitStream = this.bitStream;
        this.reservoir.bitStream = reservoirBitStream;
        LameQuantizePvt huffmanQuantizePvt = this.quantizePvt;
        this.huffmanBitCounter.quantizePvt = huffmanQuantizePvt;
        LameBitStream vbrTagBitStream = this.bitStream;
        Mp3XingHeader vbrTagTarget = this.mp3XingHeader;
        this.mp3XingHeader.lameCodec = this;
        vbrTagTarget.bitStream = vbrTagBitStream;
        Mp3MpgLibDecoder audioMpgLib = this.decoderMpgLib;
        LameParseOptions audioParseOptions = this.parseOptions;
        AudioStreamDecoder audioTarget = this.audioStreamDecoder;
        this.audioStreamDecoder.parseOptions = audioParseOptions;
        audioTarget.mpgLib = audioMpgLib;
        LamePresets parsePresets = this.presets;
        LameId3Tag parseId3Tag = this.id3Tag;
        LameParseOptions parseTarget = this.parseOptions;
        this.parseOptions.id3Tag = parseId3Tag;
        parseTarget.presets = parsePresets;
        Mp3MpglibInterface mpgInterface = this.mpglibInterface;
        this.decoderMpgLib.mpglibInterface = mpgInterface;
        Mp3XingHeader interfaceVbrTag = this.mp3XingHeader;
        this.mpglibInterface.mp3XingHeader = interfaceVbrTag;
        LameCodec lameCodec;
        LameCodec codec = lameCodec = this;
        lameCodec.globalFlags.classId = -487877L;
        codec.globalFlags.internalFlags = new LameInternalFlags();
        LameInternalFlags internalFlags = codec.globalFlags.internalFlags;
        Mp3ChannelMode initialMode = Mp3ChannelMode.NOT_SET;
        LameGlobalFlags gfp = codec.globalFlags;
        codec.globalFlags.mp3ChannelMode = initialMode;
        codec.globalFlags.original = 1;
        int setting = 44100;
        gfp = codec.globalFlags;
        codec.globalFlags.inSampleRate = setting;
        setting = 2;
        gfp = codec.globalFlags;
        codec.globalFlags.numChannels = setting;
        codec.globalFlags.numSamples = -1;
        codec.globalFlags.writeVbrTag = true;
        setting = -1;
        gfp = codec.globalFlags;
        codec.globalFlags.quality = setting;
        codec.globalFlags.shortBlocks = 0;
        internalFlags.subblockGain = -1;
        codec.globalFlags.lowpassFreq = 0;
        codec.globalFlags.highpassFreq = 0;
        codec.globalFlags.lowpassWidth = -1;
        codec.globalFlags.highpassWidth = -1;
        setting = LameVbrMode.VBR_OFF;
        gfp = codec.globalFlags;
        codec.globalFlags.vbrMode = setting;
        setting = 4;
        gfp = codec.globalFlags;
        codec.globalFlags.vbrQuality = setting;
        codec.globalFlags.athCurve = -1.0f;
        codec.globalFlags.vbrMeanBitrateKbps = 128;
        codec.globalFlags.vbrMinBitrateKbps = 0;
        codec.globalFlags.vbrMaxBitrateKbps = 0;
        codec.globalFlags.vbrHardMin = 0;
        internalFlags.vbrMinBitrateIndex = 1;
        internalFlags.vbrMaxBitrateIndex = 13;
        codec.globalFlags.quantComp = -1;
        codec.globalFlags.quantCompShort = -1;
        codec.globalFlags.msFix = -1.0f;
        internalFlags.resampleRatio = 1.0;
        internalFlags.oldValue[0] = 180;
        internalFlags.oldValue[1] = 180;
        internalFlags.currentStep[0] = 4;
        internalFlags.currentStep[1] = 4;
        internalFlags.maskingLower = 1.0f;
        internalFlags.nsPsy.attackThreshold = -1.0f;
        internalFlags.nsPsy.attackThresholdShort = -1.0f;
        codec.globalFlags.scale = -1.0f;
        codec.globalFlags.athaaType = -1;
        codec.globalFlags.athType = -1;
        codec.globalFlags.athaaLoudApprox = -1;
        codec.globalFlags.athaaSensitivity = 0.0f;
        codec.globalFlags.useTemporal = null;
        codec.globalFlags.interChRatio = -1.0f;
        internalFlags.mfSamplesToEncode = 1728;
        codec.globalFlags.encoderPadding = 0;
        internalFlags.mfSize = 528;
        setting = 0;
        gfp = codec.globalFlags;
        codec.globalFlags.findReplayGain = (setting != 0);
        codec.globalFlags.decodeOnTheFly = false;
        internalFlags.decodeOnTheFly = false;
        internalFlags.findReplayGain = false;
        internalFlags.findPeakSample = false;
        internalFlags.radioGain = 0;
        internalFlags.audiophileGain = 0;
        internalFlags.noclipGainChange = 0;
        internalFlags.noclipScale = -1.0f;
        codec.globalFlags.preset = 0;
        setting = 1;
        gfp = codec.globalFlags;
        codec.globalFlags.writeId3TagAutomatic = (setting != 0);
        lameCodec.globalFlags.lameAllocatedGfp = 1;
    }

    private float filterCoefficient(float normalizedFreq) {
        if (normalizedFreq > 1.0) {
            return 0.0f;
        }
        if (normalizedFreq <= 0.0) {
            return 1.0f;
        }
        return (float)Math.cos(1.5707963267948966 * normalizedFreq);
    }

    private void optimumBandwidth(LameLowPassLimit bandPass, int bitrate) {
        LameBandPassEntry[] bandPassTable = new LameBandPassEntry[]{new LameBandPassEntry(8, 2000), new LameBandPassEntry(16, 3700), new LameBandPassEntry(24, 3900), new LameBandPassEntry(32, 5500), new LameBandPassEntry(40, 7000), new LameBandPassEntry(48, 7500), new LameBandPassEntry(56, 10000), new LameBandPassEntry(64, 11000), new LameBandPassEntry(80, 13500), new LameBandPassEntry(96, 15100), new LameBandPassEntry(112, 15600), new LameBandPassEntry(128, 17000), new LameBandPassEntry(160, 17500), new LameBandPassEntry(192, 18600), new LameBandPassEntry(224, 19400), new LameBandPassEntry(256, 19700), new LameBandPassEntry(320, 20500)};
        bitrate = this.nearestBitrateFullIndex(bitrate);
        bandPass.lowpassFreq = bandPassTable[bitrate].lowpass;
    }

    private double linearInterpolate(double x, double y, double z) {
        return x + z * (y - x);
    }

    private int findNearestBitrate(int bitrate, int version, int sampleRate) {
        if (sampleRate < 16000) {
            version = 2;
        }
        sampleRate = LameEncoderTables.BITRATE_TABLE[version][1];
        for (int j = 2; j <= 14; ++j) {
            if (LameEncoderTables.BITRATE_TABLE[version][j] <= 0 || Math.abs(LameEncoderTables.BITRATE_TABLE[version][j] - bitrate) >= Math.abs(sampleRate - bitrate)) continue;
            sampleRate = LameEncoderTables.BITRATE_TABLE[version][j];
        }
        return sampleRate;
    }

    public final int nearestBitrateFullIndex(int bitrate) {
        int[] fullBitrateTable = new int[]{8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320};
        int upperBitrate = fullBitrateTable[16];
        int upperIndex = 16;
        int lowerBitrate = fullBitrateTable[16];
        int lowerIndex = 16;
        for (int j = 0; j < 16; ++j) {
            if (Math.max(bitrate, fullBitrateTable[j + 1]) != bitrate) {
                upperBitrate = fullBitrateTable[j + 1];
                upperIndex = j + 1;
                lowerBitrate = fullBitrateTable[j];
                lowerIndex = j;
                break;
            }
        }
        if (upperBitrate - bitrate > bitrate - lowerBitrate) {
            return lowerIndex;
        }
        return upperIndex;
    }

    private int sampleFrequencyIndex(int sampleRate) {
        switch (sampleRate) {
            case 44100:
                int version44100 = 1;
                this.globalFlags.version = version44100;
                return 0;
            case 48000:
                int version48000 = 1;
                this.globalFlags.version = version48000;
                return 1;
            case 32000:
                int version32000 = 1;
                this.globalFlags.version = version32000;
                return 2;
            case 22050:
                int version22050 = 0;
                this.globalFlags.version = version22050;
                return 0;
            case 24000:
                int version24000 = 0;
                this.globalFlags.version = version24000;
                return 1;
            case 16000:
                int version16000 = 0;
                this.globalFlags.version = version16000;
                return 2;
            case 11025:
                int version11025 = 0;
                this.globalFlags.version = version11025;
                return 0;
            case 12000:
                int version12000 = 0;
                this.globalFlags.version = version12000;
                return 1;
            case 8000:
                int version8000 = 0;
                this.globalFlags.version = version8000;
                return 2;
        }
        int versionUnknown = 0;
        this.globalFlags.version = versionUnknown;
        return -1;
    }

    public final int bitrateIndex(int bitrate, int version, int sampleRate) {
        if (sampleRate < 16000) {
            version = 2;
        }
        for (sampleRate = 0; sampleRate <= 14; ++sampleRate) {
            if (LameEncoderTables.BITRATE_TABLE[version][sampleRate] <= 0 || LameEncoderTables.BITRATE_TABLE[version][sampleRate] != bitrate) continue;
            return sampleRate;
        }
        return -1;
    }

    public final int initParams() {
        LameInternalFlags internalFlags = this.globalFlags.internalFlags;
        this.globalFlags.internalFlags.classId = 0L;
        if (internalFlags.ath == null) {
            internalFlags.ath = new LameAthData();
        }
        if (internalFlags.psyAdjust == null) {
            internalFlags.psyAdjust = new LamePsyAdjust();
        }
        if (internalFlags.replayGainData == null) {
            internalFlags.replayGainData = new LameReplayGain();
        }
        internalFlags.channelsIn = this.globalFlags.numChannels;
        if (internalFlags.channelsIn == 1) {
            this.globalFlags.mp3ChannelMode = Mp3ChannelMode.MONO;
        }
        internalFlags.channelsOut = this.globalFlags.mp3ChannelMode == Mp3ChannelMode.MONO ? 1 : 2;
        internalFlags.modeExt = 2;
        if (this.globalFlags.mp3ChannelMode == Mp3ChannelMode.MONO) {
            this.globalFlags.forceMs = false;
        }
        if (this.globalFlags.vbrMode == LameVbrMode.VBR_OFF && this.globalFlags.vbrMeanBitrateKbps != 128) {
            if (this.globalFlags.bitrate == 0) {
                int meanBitrate = this.globalFlags.vbrMeanBitrateKbps;
                this.globalFlags.bitrate = meanBitrate;
            }
        }
        if (this.globalFlags.vbrMode != LameVbrMode.VBR_OFF) {
            if (this.globalFlags.vbrMode != LameVbrMode.VBR_MTRH) {
                if (this.globalFlags.vbrMode != LameVbrMode.VBR_MT) {
                    this.globalFlags.freeFormat = false;
                }
            }
        }
        if (this.globalFlags.vbrMode == LameVbrMode.VBR_OFF) {
            if (this.globalFlags.bitrate == 0 && LameBitStream.nearlyEqual(this.globalFlags.compressionRatio, 0.0f)) {
                this.globalFlags.compressionRatio = 11.025f;
            }
        }
        if (this.globalFlags.vbrMode == LameVbrMode.VBR_OFF && this.globalFlags.compressionRatio > 0.0f) {
            if (this.globalFlags.outSampleRate == 0) {
                int outSampleRate = (int)(0.97 * this.globalFlags.inSampleRate);
                outSampleRate = outSampleRate <= 8000 ? 8000 : (outSampleRate <= 11025 ? 11025 : (outSampleRate <= 12000 ? 12000 : (outSampleRate <= 16000 ? 16000 : (outSampleRate <= 22050 ? 22050 : (outSampleRate <= 24000 ? 24000 : (outSampleRate <= 32000 ? 32000 : (outSampleRate <= 44100 ? 44100 : 48000)))))));
                this.globalFlags.outSampleRate = outSampleRate;
            }
            int bitrate = (int)(((this.globalFlags.outSampleRate << 4) * internalFlags.channelsOut) / (1000.0f * this.globalFlags.compressionRatio));
            this.globalFlags.bitrate = bitrate;
            internalFlags.sampleRateIndex = this.sampleFrequencyIndex(this.globalFlags.outSampleRate);
            if (!this.globalFlags.freeFormat) {
                LameGlobalFlags bitrateFlags = this.globalFlags;
                LameGlobalFlags versionFlags = this.globalFlags;
                bitrate = this.findNearestBitrate(bitrateFlags.bitrate, versionFlags.version, this.globalFlags.outSampleRate);
                this.globalFlags.bitrate = bitrate;
            }
        }
        if (this.globalFlags.outSampleRate != 0) {
            if (this.globalFlags.getOutSampleRate() < 16000) {
                this.globalFlags.vbrMeanBitrateKbps = Math.max(this.globalFlags.vbrMeanBitrateKbps, 8);
                this.globalFlags.vbrMeanBitrateKbps = Math.min(this.globalFlags.vbrMeanBitrateKbps, 64);
            } else if (this.globalFlags.getOutSampleRate() < 32000) {
                this.globalFlags.vbrMeanBitrateKbps = Math.max(this.globalFlags.vbrMeanBitrateKbps, 8);
                this.globalFlags.vbrMeanBitrateKbps = Math.min(this.globalFlags.vbrMeanBitrateKbps, 160);
            } else {
                this.globalFlags.vbrMeanBitrateKbps = Math.max(this.globalFlags.vbrMeanBitrateKbps, 32);
                this.globalFlags.vbrMeanBitrateKbps = Math.min(this.globalFlags.vbrMeanBitrateKbps, 320);
            }
        }
        if (this.globalFlags.lowpassFreq == 0) {
            double lowpassFreq = 16000.0;
            switch (this.globalFlags.getVbrMode()) {
                case LameVbrMode.VBR_OFF:
                    LameLowPassLimit cbrLowPass = new LameLowPassLimit();
                    this.optimumBandwidth(cbrLowPass, this.globalFlags.getBitrate());
                    lowpassFreq = cbrLowPass.lowpassFreq;
                    break;
                case LameVbrMode.VBR_ABR:
                    LameLowPassLimit abrLowPass = new LameLowPassLimit();
                    this.optimumBandwidth(abrLowPass, this.globalFlags.vbrMeanBitrateKbps);
                    lowpassFreq = abrLowPass.lowpassFreq;
                    break;
                case LameVbrMode.VBR_RH:
                    int[] vbrRhFreqTable = new int[]{19500, 19000, 18600, 18000, 17500, 16000, 15600, 14900, 12500, 10000, 3950};
                    if (0 <= this.globalFlags.getVbrQuality() && this.globalFlags.getVbrQuality() <= 9) {
                        double lowerFreq = vbrRhFreqTable[this.globalFlags.getVbrQuality()];
                        double upperFreq = vbrRhFreqTable[this.globalFlags.getVbrQuality() + 1];
                        double fraction = this.globalFlags.vbrQualityFraction;
                        lowpassFreq = this.linearInterpolate(lowerFreq, upperFreq, fraction);
                        break;
                    }
                    lowpassFreq = 19500.0;
                    break;
                default:
                    int[] vbrMtrhFreqTable = new int[]{19500, 19000, 18500, 18000, 17500, 16500, 15500, 14500, 12500, 9500, 3950};
                    if (0 <= this.globalFlags.getVbrQuality() && this.globalFlags.getVbrQuality() <= 9) {
                        double baseFreq = vbrMtrhFreqTable[this.globalFlags.getVbrQuality()];
                        double nextFreq = vbrMtrhFreqTable[this.globalFlags.getVbrQuality() + 1];
                        double vbrFraction = this.globalFlags.vbrQualityFraction;
                        lowpassFreq = this.linearInterpolate(baseFreq, nextFreq, vbrFraction);
                        break;
                    }
                    lowpassFreq = 19500.0;
            }
            if (this.globalFlags.getMode() == Mp3ChannelMode.MONO && (this.globalFlags.getVbrMode() == LameVbrMode.VBR_OFF || this.globalFlags.getVbrMode() == LameVbrMode.VBR_ABR)) {
                lowpassFreq *= 1.5;
            }
            this.globalFlags.lowpassFreq = (int)lowpassFreq;
        }
        int inSampleRate;
        int suggestedSampleRate;
        if (this.globalFlags.getOutSampleRate() == 0) {
            if (2 * this.globalFlags.lowpassFreq > this.globalFlags.getInSampleRate()) {
                this.globalFlags.lowpassFreq = this.globalFlags.getInSampleRate() / 2;
            }
            inSampleRate = this.globalFlags.getInSampleRate();
            int lowpass = this.globalFlags.lowpassFreq;
            suggestedSampleRate = 44100;
            if (inSampleRate >= 48000) {
                suggestedSampleRate = 48000;
            } else if (inSampleRate >= 44100) {
                suggestedSampleRate = 44100;
            } else if (inSampleRate >= 32000) {
                suggestedSampleRate = 32000;
            } else if (inSampleRate >= 24000) {
                suggestedSampleRate = 24000;
            } else if (inSampleRate >= 22050) {
                suggestedSampleRate = 22050;
            } else if (inSampleRate >= 16000) {
                suggestedSampleRate = 16000;
            } else if (inSampleRate >= 12000) {
                suggestedSampleRate = 12000;
            } else if (inSampleRate >= 11025) {
                suggestedSampleRate = 11025;
            } else if (inSampleRate >= 8000) {
                suggestedSampleRate = 8000;
            }
            int newOutSampleRate;
            if (lowpass == -1) {
                newOutSampleRate = suggestedSampleRate;
            } else {
                if (lowpass <= 15960) {
                    suggestedSampleRate = 44100;
                }
                if (lowpass <= 15250) {
                    suggestedSampleRate = 32000;
                }
                if (lowpass <= 11220) {
                    suggestedSampleRate = 24000;
                }
                if (lowpass <= 9970) {
                    suggestedSampleRate = 22050;
                }
                if (lowpass <= 7230) {
                    suggestedSampleRate = 16000;
                }
                if (lowpass <= 5420) {
                    suggestedSampleRate = 12000;
                }
                if (lowpass <= 4510) {
                    suggestedSampleRate = 11025;
                }
                if (lowpass <= 3970) {
                    suggestedSampleRate = 8000;
                }
                newOutSampleRate = inSampleRate < suggestedSampleRate ? (inSampleRate > 44100 ? 48000 : (inSampleRate > 32000 ? 44100 : (inSampleRate > 24000 ? 32000 : (inSampleRate > 22050 ? 24000 : (inSampleRate > 16000 ? 22050 : (inSampleRate > 12000 ? 16000 : (inSampleRate > 11025 ? 12000 : (inSampleRate > 8000 ? 11025 : 8000)))))))) : suggestedSampleRate;
            }
            this.globalFlags.setOutSampleRate(newOutSampleRate);
        }
        this.globalFlags.lowpassFreq = Math.min(20500, this.globalFlags.lowpassFreq);
        this.globalFlags.lowpassFreq = Math.min(this.globalFlags.getOutSampleRate() / 2, this.globalFlags.lowpassFreq);
        if (this.globalFlags.getVbrMode() == LameVbrMode.VBR_OFF) {
            this.globalFlags.compressionRatio = ((this.globalFlags.getOutSampleRate() << 4) * internalFlags.channelsOut) / (1000.0f * this.globalFlags.getBitrate());
        }
        if (this.globalFlags.getVbrMode() == LameVbrMode.VBR_ABR) {
            this.globalFlags.compressionRatio = ((this.globalFlags.getOutSampleRate() << 4) * internalFlags.channelsOut) / (1000.0f * this.globalFlags.vbrMeanBitrateKbps);
        }
        if (!this.globalFlags.writeVbrTag) {
            this.globalFlags.setFindReplayGain(false);
            this.globalFlags.decodeOnTheFly = false;
            internalFlags.findPeakSample = false;
        }
        internalFlags.findReplayGain = this.globalFlags.findReplayGain;
        internalFlags.decodeOnTheFly = this.globalFlags.decodeOnTheFly;
        if (internalFlags.decodeOnTheFly) {
            internalFlags.findPeakSample = true;
        }
        int pos;
        if (internalFlags.findReplayGain) {
            long outRate = this.globalFlags.getOutSampleRate();
            LameReplayGain replayGain = internalFlags.replayGainData;
            for (pos = 0; pos < 10; ++pos) {
                replayGain.rightOutBuf[pos] = 0.0f;
                replayGain.rightStepBuf[pos] = 0.0f;
                replayGain.rightInPreBuf[pos] = 0.0f;
                replayGain.leftOutBuf[pos] = 0.0f;
                replayGain.leftStepBuf[pos] = 0.0f;
                replayGain.leftInPreBuf[pos] = 0.0f;
            }
            switch ((int)outRate) {
                case 48000:
                    replayGain.freqIndex = 0;
                    break;
                case 44100:
                    replayGain.freqIndex = 1;
                    break;
                case 32000:
                    replayGain.freqIndex = 2;
                    break;
                case 24000:
                    replayGain.freqIndex = 3;
                    break;
                case 22050:
                    replayGain.freqIndex = 4;
                    break;
                case 16000:
                    replayGain.freqIndex = 5;
                    break;
                case 12000:
                    replayGain.freqIndex = 6;
                    break;
                case 11025:
                    replayGain.freqIndex = 7;
                    break;
                case 8000:
                    replayGain.freqIndex = 8;
                    break;
                default:
                    this.globalFlags.internalFlags = null;
                    return -6;
            }
            replayGain.sampleWindow = (int)((outRate + 20L - 1L) / 20L);
            replayGain.leftSum = 0.0;
            replayGain.rightSum = 0.0;
            replayGain.totalSamples = 0;
            Arrays.fill(replayGain.trackHistogram, 0);
            replayGain.leftInPre = 10;
            replayGain.rightInPre = 10;
            replayGain.leftStep = 10;
            replayGain.rightStep = 10;
            replayGain.leftOut = 10;
            replayGain.rightOut = 10;
            Arrays.fill(replayGain.albumHistogram, 0);
        }
        if (internalFlags.decodeOnTheFly && !this.globalFlags.decodeOnly) {
            if (internalFlags.decoderState != null) {
                this.mpgLib.exitDecoder(internalFlags.decoderState);
            }
            internalFlags.decoderState = this.mpgLib.initDecoder();
        }
        internalFlags.modeGranules = this.globalFlags.getOutSampleRate() <= 24000 ? 1 : 2;
        int frameValue = 576 * internalFlags.modeGranules;
        this.globalFlags.frameSize = frameValue;
        frameValue = 576;
        this.globalFlags.encoderDelay = frameValue;
        internalFlags.resampleRatio = (double)this.globalFlags.getInSampleRate() / (double)this.globalFlags.getOutSampleRate();
        switch (this.globalFlags.getVbrMode()) {
            case LameVbrMode.VBR_RH: 
            case LameVbrMode.VBR_MT: 
            case LameVbrMode.VBR_MTRH:
                float[] vbrCompressionRatios = new float[]{5.7f, 6.5f, 7.3f, 8.2f, 10.0f, 11.9f, 13.0f, 14.0f, 15.0f, 16.5f};
                this.globalFlags.compressionRatio = vbrCompressionRatios[this.globalFlags.getVbrQuality()];
                break;
            case LameVbrMode.VBR_ABR:
                this.globalFlags.compressionRatio = ((this.globalFlags.getOutSampleRate() << 4) * internalFlags.channelsOut) / (1000.0f * this.globalFlags.vbrMeanBitrateKbps);
                break;
            default:
                this.globalFlags.compressionRatio = ((this.globalFlags.getOutSampleRate() << 4) * internalFlags.channelsOut) / (1000.0f * this.globalFlags.getBitrate());
        }
        if (this.globalFlags.getMode() == Mp3ChannelMode.NOT_SET) {
            this.globalFlags.setMode(Mp3ChannelMode.JOINT_STEREO);
        }
        if (this.globalFlags.highpassFreq > 0) {
            internalFlags.highpass1 = 2.0f * this.globalFlags.highpassFreq;
            internalFlags.highpass2 = this.globalFlags.highpassWidth >= 0 ? 2.0f * (this.globalFlags.highpassFreq + this.globalFlags.highpassWidth) : 2.0f * this.globalFlags.highpassFreq;
            internalFlags.highpass1 /= (float)this.globalFlags.getOutSampleRate();
            internalFlags.highpass2 /= (float)this.globalFlags.getOutSampleRate();
        } else {
            internalFlags.highpass1 = 0.0f;
            internalFlags.highpass2 = 0.0f;
        }
        if (this.globalFlags.lowpassFreq > 0) {
            internalFlags.lowpass2 = 2.0f * this.globalFlags.lowpassFreq;
            if (this.globalFlags.lowpassWidth >= 0) {
                internalFlags.lowpass1 = 2.0f * (this.globalFlags.lowpassFreq - this.globalFlags.lowpassWidth);
                if (internalFlags.lowpass1 < 0.0f) {
                    internalFlags.lowpass1 = 0.0f;
                }
            } else {
                internalFlags.lowpass1 = 2.0f * this.globalFlags.lowpassFreq;
            }
            internalFlags.lowpass1 /= (float)this.globalFlags.getOutSampleRate();
            internalFlags.lowpass2 /= (float)this.globalFlags.getOutSampleRate();
        } else {
            internalFlags.lowpass1 = 0.0f;
            internalFlags.lowpass2 = 0.0f;
        }
        LameInternalFlags filterFlags = this.globalFlags.internalFlags;
        inSampleRate = 32;
        suggestedSampleRate = -1;
        if (filterFlags.lowpass1 > 0.0f) {
            int minLowpassBand = 999;
            for (int j = 0; j <= 31; ++j) {
                float lowBandFreq = (float)(j / 31.0);
                if (lowBandFreq >= filterFlags.lowpass2) {
                    inSampleRate = Math.min(inSampleRate, j);
                }
                if (!(filterFlags.lowpass1 < lowBandFreq) || !(lowBandFreq < filterFlags.lowpass2)) continue;
                minLowpassBand = Math.min(minLowpassBand, j);
            }
            filterFlags.lowpass1 = minLowpassBand == 999 ? (inSampleRate - 0.75f) / 31.0f : (minLowpassBand - 0.75f) / 31.0f;
            filterFlags.lowpass2 = inSampleRate / 31.0f;
        }
        if (filterFlags.highpass2 > 0.0f && filterFlags.highpass2 < 0.021774193548387097) {
            filterFlags.highpass1 = 0.0f;
            filterFlags.highpass2 = 0.0f;
            EditorGlobals.logError("Highpass filter disabled: highpass frequency too small");
        }
        if (filterFlags.highpass2 > 0.0f) {
            int maxHighpassBand = -1;
            for (int j = 0; j <= 31; ++j) {
                float highBandFreq = j / 31.0f;
                if (highBandFreq <= filterFlags.highpass1) {
                    suggestedSampleRate = Math.max(suggestedSampleRate, j);
                }
                if (!(filterFlags.highpass1 < highBandFreq) || !(highBandFreq < filterFlags.highpass2)) continue;
                maxHighpassBand = Math.max(maxHighpassBand, j);
            }
            filterFlags.highpass1 = suggestedSampleRate / 31.0f;
            filterFlags.highpass2 = maxHighpassBand == -1 ? (suggestedSampleRate + 0.75f) / 31.0f : (maxHighpassBand + 0.75f) / 31.0f;
        }
        int band;
        for (band = 0; band < 32; ++band) {
            float bandFreq = band / 31.0f;
            double highpassCoef = filterFlags.highpass2 > filterFlags.highpass1 ? (double)this.filterCoefficient((filterFlags.highpass2 - bandFreq) / (filterFlags.highpass2 - filterFlags.highpass1 + 1.0E-20f)) : 1.0;
            double lowpassCoef = filterFlags.lowpass2 > filterFlags.lowpass1 ? (double)this.filterCoefficient((bandFreq - filterFlags.lowpass1) / (filterFlags.lowpass2 - filterFlags.lowpass1 + 1.0E-20f)) : 1.0;
            filterFlags.ampFilter[band] = (float)(highpassCoef * lowpassCoef);
        }
        internalFlags.sampleRateIndex = this.sampleFrequencyIndex(this.globalFlags.getOutSampleRate());
        if (internalFlags.sampleRateIndex < 0) {
            this.globalFlags.internalFlags = null;
            return -1;
        }
        if (this.globalFlags.getVbrMode() == LameVbrMode.VBR_OFF) {
            if (this.globalFlags.freeFormat) {
                internalFlags.bitrateIndex = 0;
            } else {
                this.globalFlags.setBitrate(this.findNearestBitrate(this.globalFlags.getBitrate(), this.globalFlags.getVersion(), this.globalFlags.getOutSampleRate()));
                internalFlags.bitrateIndex = this.bitrateIndex(this.globalFlags.getBitrate(), this.globalFlags.getVersion(), this.globalFlags.getOutSampleRate());
                if (internalFlags.bitrateIndex <= 0) {
                    this.globalFlags.internalFlags = null;
                    return -1;
                }
            }
        } else {
            internalFlags.bitrateIndex = 1;
        }
        if (this.globalFlags.analysis) {
            this.globalFlags.writeVbrTag = false;
        }
        if (internalFlags.plottingData != null) {
            this.globalFlags.writeVbrTag = false;
        }
        filterFlags = internalFlags;
        LameBitStream bs = this.bitStream;
        this.bitStream.buffer = new byte[147456];
        LameInternalFlags headerFlags = filterFlags;
        headerFlags.headerWriteIndex = 0;
        headerFlags.headerReadIndex = 0;
        filterFlags.headers[filterFlags.headerReadIndex].writeTiming = 0;
        bs.bufferByteIndex = -1;
        bs.bufferBitIndex = 0;
        bs.totalBits = 0;
        int sfbTableIndex = internalFlags.sampleRateIndex + 3 * this.globalFlags.getVersion() + 6 * (this.globalFlags.getOutSampleRate() < 16000 ? 1 : 0);
        int sfb;
        for (sfb = 0; sfb < 23; ++sfb) {
            internalFlags.scaleFactorBands.longBounds[sfb] = this.quantizePvt.sfBandIndex[sfbTableIndex].longBounds[sfb];
        }
        for (sfb = 0; sfb < 7; ++sfb) {
            band = (internalFlags.scaleFactorBands.longBounds[22] - internalFlags.scaleFactorBands.longBounds[21]) / 6;
            int longStart;
            internalFlags.scaleFactorBands.psfb21Bounds[sfb] = longStart = internalFlags.scaleFactorBands.longBounds[21] + sfb * band;
        }
        internalFlags.scaleFactorBands.psfb21Bounds[6] = 576;
        for (sfb = 0; sfb < 14; ++sfb) {
            internalFlags.scaleFactorBands.shortBounds[sfb] = this.quantizePvt.sfBandIndex[sfbTableIndex].shortBounds[sfb];
        }
        for (sfb = 0; sfb < 7; ++sfb) {
            band = (internalFlags.scaleFactorBands.shortBounds[13] - internalFlags.scaleFactorBands.shortBounds[12]) / 6;
            int shortStart;
            internalFlags.scaleFactorBands.psfb12Bounds[sfb] = shortStart = internalFlags.scaleFactorBands.shortBounds[12] + sfb * band;
        }
        internalFlags.scaleFactorBands.psfb12Bounds[6] = 192;
        if (this.globalFlags.getVersion() == 1) {
            internalFlags.sideInfoLength = internalFlags.channelsOut == 1 ? 21 : 36;
        } else {
            internalFlags.sideInfoLength = internalFlags.channelsOut == 1 ? 13 : 21;
        }
        if (this.globalFlags.errorProtection) {
            internalFlags.sideInfoLength += 2;
        }
        LameInternalFlags histogramFlags = this.globalFlags.internalFlags;
        this.globalFlags.frameNum = 0;
        if (this.globalFlags.writeId3TagAutomatic) {
            LameGlobalFlags id3Flags = this.globalFlags;
            LameId3Tag id3Tag = this.id3Tag;
            LameInternalFlags id3InternalFlags = id3Flags.internalFlags;
            if ((id3InternalFlags.tagSpec.flags & 1) != 0 && 0 == (id3InternalFlags.tagSpec.flags & 4)) {
                int tagSize = id3Tag.getId3v2Tag(id3Flags, null, 0);
                byte[] id3TagBuffer = new byte[tagSize];
                int writtenSize = id3Tag.getId3v2Tag(id3Flags, id3TagBuffer, tagSize);
                if (writtenSize <= tagSize) {
                    for (pos = 0; pos < writtenSize; ++pos) {
                        id3Tag.bitStream.addDummyByte(id3Flags, id3TagBuffer[pos] & 0xFF, 1);
                    }
                }
            }
        }
        histogramFlags.bitrateStereoModeHist = new int[16][5];
        histogramFlags.bitrateBlockTypeHist = new int[16][6];
        histogramFlags.peakSample = 0.0f;
        if (this.globalFlags.writeVbrTag) {
            LameGlobalFlags xingFlags = this.globalFlags;
            Mp3XingHeader xingHeader = this.mp3XingHeader;
            LameInternalFlags xingInternalFlags = xingFlags.internalFlags;
            int kbps = 1 == xingFlags.getVersion() ? 128 : (xingFlags.getOutSampleRate() < 16000 ? 32 : 64);
            if (xingFlags.getVbrMode() == LameVbrMode.VBR_OFF) {
                kbps = xingFlags.getBitrate();
            }
            int totalFrameSize = (xingFlags.getVersion() + 1) * 72000 * kbps / xingFlags.getOutSampleRate();
            int minFrameSize = xingInternalFlags.sideInfoLength + 156;
            xingInternalFlags.vbrSeekTable.totalFrameSize = totalFrameSize;
            if (totalFrameSize < minFrameSize || totalFrameSize > 2880) {
                xingFlags.writeVbrTag = false;
            } else {
                xingInternalFlags.vbrSeekTable.vbrFrameCount = 0;
                xingInternalFlags.vbrSeekTable.bytesWritten = 0;
                xingInternalFlags.vbrSeekTable.sum = 0;
                xingInternalFlags.vbrSeekTable.seen = 0;
                xingInternalFlags.vbrSeekTable.want = 1;
                xingInternalFlags.vbrSeekTable.pos = 0;
                if (xingInternalFlags.vbrSeekTable.bag == null) {
                    xingInternalFlags.vbrSeekTable.bag = new int[400];
                    xingInternalFlags.vbrSeekTable.size = 400;
                }
                byte[] buffer = new byte[2880];
                LameInternalFlags headerInternalFlags = xingFlags.internalFlags;
                buffer[0] = xingHeader.shiftInBitsValue(buffer[0], 8, 255);
                buffer[1] = xingHeader.shiftInBitsValue(buffer[1], 3, 7);
                buffer[1] = xingHeader.shiftInBitsValue(buffer[1], 1, xingFlags.getOutSampleRate() < 16000 ? 0 : 1);
                buffer[1] = xingHeader.shiftInBitsValue(buffer[1], 1, xingFlags.getVersion());
                buffer[1] = xingHeader.shiftInBitsValue(buffer[1], 2, 1);
                buffer[1] = xingHeader.shiftInBitsValue(buffer[1], 1, !xingFlags.errorProtection ? 1 : 0);
                buffer[2] = xingHeader.shiftInBitsValue(buffer[2], 4, headerInternalFlags.bitrateIndex);
                buffer[2] = xingHeader.shiftInBitsValue(buffer[2], 2, headerInternalFlags.sampleRateIndex);
                buffer[2] = xingHeader.shiftInBitsValue(buffer[2], 1, 0);
                buffer[2] = xingHeader.shiftInBitsValue(buffer[2], 1, xingFlags.extension);
                Mp3ChannelMode channelMode = xingFlags.getMode();
                buffer[3] = xingHeader.shiftInBitsValue(buffer[3], 2, channelMode.modeId);
                buffer[3] = xingHeader.shiftInBitsValue(buffer[3], 2, headerInternalFlags.modeExt);
                buffer[3] = xingHeader.shiftInBitsValue(buffer[3], 1, xingFlags.copyright);
                buffer[3] = xingHeader.shiftInBitsValue(buffer[3], 1, xingFlags.original);
                buffer[3] = xingHeader.shiftInBitsValue(buffer[3], 2, xingFlags.emphasis);
                buffer[0] = -1;
                byte headerByte = (byte)(buffer[1] & 0xF1);
                int headerKbps = 1 == xingFlags.getVersion() ? 128 : (xingFlags.getOutSampleRate() < 16000 ? 32 : 64);
                if (xingFlags.getVbrMode() == LameVbrMode.VBR_OFF) {
                    headerKbps = xingFlags.getBitrate();
                }
                byte bitrateBits = xingFlags.freeFormat ? (byte)0 : (byte)(16 * xingHeader.lameCodec.bitrateIndex(headerKbps, xingFlags.getVersion(), xingFlags.getOutSampleRate()));
                if (xingFlags.getVersion() == 1) {
                    buffer[1] = (byte)(headerByte | 0xA);
                } else {
                    buffer[1] = (byte)(headerByte | 2);
                }
                headerByte = (byte)(buffer[2] & 0xD);
                buffer[2] = (byte)(bitrateBits | headerByte);
                int bytesToWrite = xingInternalFlags.vbrSeekTable.totalFrameSize;
                // int index (InitVbrTag); the recovery reused a byte local, which wrapped at 127 and overran the bit stream buffer
                for (int byteIndex = 0; byteIndex < bytesToWrite; ++byteIndex) {
                    xingHeader.bitStream.addDummyByte(xingFlags, buffer[byteIndex] & 0xFF, 1);
                }
            }
        }
        internalFlags.classId = -487877L;
        for (int i = 0; i < 19; ++i) {
            internalFlags.nsPsy.peFirBuf[i] = 700 * internalFlags.modeGranules * internalFlags.channelsOut;
        }
        if (this.globalFlags.athType == -1) {
            this.globalFlags.athType = 4;
        }
        assert this.globalFlags.getVbrQuality() <= 9;
        assert this.globalFlags.getVbrQuality() >= 0;
        switch (this.globalFlags.getVbrMode()) {
            case LameVbrMode.VBR_MT:
                this.globalFlags.setVbrMode(LameVbrMode.VBR_MTRH);
            case LameVbrMode.VBR_MTRH:
                if (this.globalFlags.useTemporal == null) {
                    this.globalFlags.useTemporal = Boolean.FALSE;
                }
                this.presets.applyPreset(this.globalFlags, 500 - this.globalFlags.getVbrQuality() * 10, 0);
                if (this.globalFlags.getQuality() < 0) {
                    this.globalFlags.setQuality(3);
                }
                if (this.globalFlags.getQuality() < 5) {
                    this.globalFlags.setQuality(0);
                }
                if (this.globalFlags.getQuality() > 5) {
                    this.globalFlags.setQuality(5);
                }
                internalFlags.psyAdjust.maskAdjust = this.globalFlags.maskingAdjust;
                internalFlags.psyAdjust.maskAdjustShort = this.globalFlags.maskingAdjustShort;
                internalFlags.sfb21Extra = !this.globalFlags.experimentalY && this.globalFlags.getOutSampleRate() > 44000;
                internalFlags.iterationLoop = new LameVbrNewIterationLoop();
                break;
            case LameVbrMode.VBR_RH:
                this.presets.applyPreset(this.globalFlags, 500 - this.globalFlags.getVbrQuality() * 10, 0);
                internalFlags.psyAdjust.maskAdjust = this.globalFlags.maskingAdjust;
                internalFlags.psyAdjust.maskAdjustShort = this.globalFlags.maskingAdjustShort;
                if (this.globalFlags.experimentalY) {
                    internalFlags.sfb21Extra = false;
                } else {
                    internalFlags.sfb21Extra = this.globalFlags.getOutSampleRate() > 44000;
                }
                if (this.globalFlags.getQuality() > 6) {
                    this.globalFlags.setQuality(6);
                }
                if (this.globalFlags.getQuality() < 0) {
                    this.globalFlags.setQuality(3);
                }
                internalFlags.iterationLoop = new LameVbrOldIterationLoop();
                break;
            default:
                internalFlags.sfb21Extra = false;
                if (this.globalFlags.getQuality() < 0) {
                    this.globalFlags.setQuality(3);
                }
                int vbrMode = this.globalFlags.getVbrMode();
                if (vbrMode == LameVbrMode.VBR_OFF) {
                    this.globalFlags.vbrMeanBitrateKbps = this.globalFlags.getBitrate();
                }
                this.presets.applyPreset(this.globalFlags, this.globalFlags.vbrMeanBitrateKbps, 0);
                this.globalFlags.setVbrMode(vbrMode);
                internalFlags.psyAdjust.maskAdjust = this.globalFlags.maskingAdjust;
                internalFlags.psyAdjust.maskAdjustShort = this.globalFlags.maskingAdjustShort;
                if (vbrMode == LameVbrMode.VBR_OFF) {
                    internalFlags.iterationLoop = new LameCbrIterationLoop();
                    break;
                }
                internalFlags.iterationLoop = new LameAbrIterationLoop();
                break;
        }
        if (this.globalFlags.getVbrMode() != LameVbrMode.VBR_OFF) {
            internalFlags.vbrMinBitrateIndex = 1;
            internalFlags.vbrMaxBitrateIndex = 14;
            if (this.globalFlags.getOutSampleRate() < 16000) {
                internalFlags.vbrMaxBitrateIndex = 8;
            }
            if (this.globalFlags.vbrMinBitrateKbps != 0) {
                this.globalFlags.vbrMinBitrateKbps = this.findNearestBitrate(this.globalFlags.vbrMinBitrateKbps, this.globalFlags.getVersion(), this.globalFlags.getOutSampleRate());
                internalFlags.vbrMinBitrateIndex = this.bitrateIndex(this.globalFlags.vbrMinBitrateKbps, this.globalFlags.getVersion(), this.globalFlags.getOutSampleRate());
                if (internalFlags.vbrMinBitrateIndex < 0) {
                    return -1;
                }
            }
            if (this.globalFlags.vbrMaxBitrateKbps != 0) {
                this.globalFlags.vbrMaxBitrateKbps = this.findNearestBitrate(this.globalFlags.vbrMaxBitrateKbps, this.globalFlags.getVersion(), this.globalFlags.getOutSampleRate());
                internalFlags.vbrMaxBitrateIndex = this.bitrateIndex(this.globalFlags.vbrMaxBitrateKbps, this.globalFlags.getVersion(), this.globalFlags.getOutSampleRate());
                if (internalFlags.vbrMaxBitrateIndex < 0) {
                    return -1;
                }
            }
            this.globalFlags.vbrMinBitrateKbps = LameEncoderTables.BITRATE_TABLE[this.globalFlags.getVersion()][internalFlags.vbrMinBitrateIndex];
            this.globalFlags.vbrMaxBitrateKbps = LameEncoderTables.BITRATE_TABLE[this.globalFlags.getVersion()][internalFlags.vbrMaxBitrateIndex];
            this.globalFlags.vbrMeanBitrateKbps = Math.min(LameEncoderTables.BITRATE_TABLE[this.globalFlags.getVersion()][internalFlags.vbrMaxBitrateIndex], this.globalFlags.vbrMeanBitrateKbps);
            this.globalFlags.vbrMeanBitrateKbps = Math.max(LameEncoderTables.BITRATE_TABLE[this.globalFlags.getVersion()][internalFlags.vbrMinBitrateIndex], this.globalFlags.vbrMeanBitrateKbps);
        }
        if (this.globalFlags.tune) {
            internalFlags.psyAdjust.maskAdjust += this.globalFlags.tuneValueA;
            internalFlags.psyAdjust.maskAdjustShort += this.globalFlags.tuneValueA;
        }
        LameInternalFlags qualityFlags = this.globalFlags.internalFlags;
        switch (this.globalFlags.getQuality()) {
            default:
                qualityFlags.psymodel = 0;
                qualityFlags.noiseShaping = 0;
                qualityFlags.noiseShapingAmp = 0;
                qualityFlags.noiseShapingStop = 0;
                qualityFlags.useBestHuffman = 0;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 8:
                this.globalFlags.setQuality(7);
            case 7:
                qualityFlags.psymodel = 1;
                qualityFlags.noiseShaping = 0;
                qualityFlags.noiseShapingAmp = 0;
                qualityFlags.noiseShapingStop = 0;
                qualityFlags.useBestHuffman = 0;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 6:
                qualityFlags.psymodel = 1;
                if (qualityFlags.noiseShaping == 0) {
                    qualityFlags.noiseShaping = 1;
                }
                qualityFlags.noiseShapingAmp = 0;
                qualityFlags.noiseShapingStop = 0;
                if (qualityFlags.subblockGain == -1) {
                    qualityFlags.subblockGain = 1;
                }
                qualityFlags.useBestHuffman = 0;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 5:
                qualityFlags.psymodel = 1;
                if (qualityFlags.noiseShaping == 0) {
                    qualityFlags.noiseShaping = 1;
                }
                qualityFlags.noiseShapingAmp = 0;
                qualityFlags.noiseShapingStop = 0;
                if (qualityFlags.subblockGain == -1) {
                    qualityFlags.subblockGain = 1;
                }
                qualityFlags.useBestHuffman = 0;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 4:
                qualityFlags.psymodel = 1;
                if (qualityFlags.noiseShaping == 0) {
                    qualityFlags.noiseShaping = 1;
                }
                qualityFlags.noiseShapingAmp = 0;
                qualityFlags.noiseShapingStop = 0;
                if (qualityFlags.subblockGain == -1) {
                    qualityFlags.subblockGain = 1;
                }
                qualityFlags.useBestHuffman = 1;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 3:
                qualityFlags.psymodel = 1;
                if (qualityFlags.noiseShaping == 0) {
                    qualityFlags.noiseShaping = 1;
                }
                qualityFlags.noiseShapingAmp = 1;
                qualityFlags.noiseShapingStop = 1;
                if (qualityFlags.subblockGain == -1) {
                    qualityFlags.subblockGain = 1;
                }
                qualityFlags.useBestHuffman = 1;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 2:
                qualityFlags.psymodel = 1;
                if (qualityFlags.noiseShaping == 0) {
                    qualityFlags.noiseShaping = 1;
                }
                if (qualityFlags.substepShaping == 0) {
                    qualityFlags.substepShaping = 2;
                }
                qualityFlags.noiseShapingAmp = 1;
                qualityFlags.noiseShapingStop = 1;
                if (qualityFlags.subblockGain == -1) {
                    qualityFlags.subblockGain = 1;
                }
                qualityFlags.useBestHuffman = 1;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 1:
                qualityFlags.psymodel = 1;
                if (qualityFlags.noiseShaping == 0) {
                    qualityFlags.noiseShaping = 1;
                }
                if (qualityFlags.substepShaping == 0) {
                    qualityFlags.substepShaping = 2;
                }
                qualityFlags.noiseShapingAmp = 2;
                qualityFlags.noiseShapingStop = 1;
                if (qualityFlags.subblockGain == -1) {
                    qualityFlags.subblockGain = 1;
                }
                qualityFlags.useBestHuffman = 1;
                qualityFlags.fullOuterLoop = 0;
                break;
            case 0:
                qualityFlags.psymodel = 1;
                if (qualityFlags.noiseShaping == 0) {
                    qualityFlags.noiseShaping = 1;
                }
                if (qualityFlags.substepShaping == 0) {
                    qualityFlags.substepShaping = 2;
                }
                qualityFlags.noiseShapingAmp = 2;
                qualityFlags.noiseShapingStop = 1;
                if (qualityFlags.subblockGain == -1) {
                    qualityFlags.subblockGain = 1;
                }
                qualityFlags.useBestHuffman = 1;
                qualityFlags.fullOuterLoop = 0;
        }
        internalFlags.ath.useAdjust = this.globalFlags.athaaType < 0 ? 3 : this.globalFlags.athaaType;
        internalFlags.ath.aaSensitivityP = (float)Math.pow(10.0, this.globalFlags.athaaSensitivity / -10.0);
        if (this.globalFlags.shortBlocks == 0) {
            this.globalFlags.shortBlocks = LameShortBlockMode.ALLOWED;
        }
        if (this.globalFlags.shortBlocks == LameShortBlockMode.ALLOWED && (this.globalFlags.getMode() == Mp3ChannelMode.JOINT_STEREO || this.globalFlags.getMode() == Mp3ChannelMode.STEREO)) {
            this.globalFlags.shortBlocks = LameShortBlockMode.COUPLED;
        }
        if (this.globalFlags.quantComp < 0) {
            this.globalFlags.quantComp = 1;
        }
        if (this.globalFlags.quantCompShort < 0) {
            this.globalFlags.quantCompShort = 0;
        }
        if (this.globalFlags.msFix < 0.0f) {
            this.globalFlags.msFix = 0.0f;
        }
        this.globalFlags.expNspsytune |= 1;
        if (this.globalFlags.internalFlags.nsPsy.attackThreshold < 0.0f) {
            this.globalFlags.internalFlags.nsPsy.attackThreshold = 4.4f;
        }
        if (this.globalFlags.internalFlags.nsPsy.attackThresholdShort < 0.0f) {
            this.globalFlags.internalFlags.nsPsy.attackThresholdShort = 25.0f;
        }
        if (this.globalFlags.scale < 0.0f) {
            this.globalFlags.scale = 1.0f;
        }
        if (this.globalFlags.athType < 0) {
            this.globalFlags.athType = 4;
        }
        if (this.globalFlags.athCurve < 0.0f) {
            this.globalFlags.athCurve = 4.0f;
        }
        if (this.globalFlags.athaaLoudApprox < 0) {
            this.globalFlags.athaaLoudApprox = 2;
        }
        if (this.globalFlags.interChRatio < 0.0f) {
            this.globalFlags.interChRatio = 0.0f;
        }
        if (this.globalFlags.useTemporal == null) {
            this.globalFlags.useTemporal = Boolean.TRUE;
        }
        internalFlags.fracSpF = 0;
        internalFlags.slotLag = 0;
        if (this.globalFlags.getVbrMode() == LameVbrMode.VBR_OFF) {
            internalFlags.slotLag = internalFlags.fracSpF = (int)((this.globalFlags.getVersion() + 1) * 72000L * this.globalFlags.getBitrate() % this.globalFlags.getOutSampleRate());
        }
        this.quantizePvt.iterationInit(this.globalFlags);
        this.psyModel.psymodelInit(this.globalFlags);
        return 0;
    }

    public final int close() {
        int result = 0;
        if (this.globalFlags != null && this.globalFlags.classId == -487877L) {
            LameInternalFlags internalFlags = this.globalFlags.internalFlags;
            this.globalFlags.classId = 0L;
            if (null == internalFlags || internalFlags.classId != -487877L) {
                result = -3;
            }
            if (internalFlags != null) {
                internalFlags.classId = 0L;
            }
            this.globalFlags.internalFlags = null;
            this.globalFlags.lameAllocatedGfp = 0;
        }
        return result;
    }

    static final class LameBandPassEntry {
        public int lowpass;

        public LameBandPassEntry(int bitrate, int lowpassFreq) {
            this.lowpass = lowpassFreq;
        }
    }
}
