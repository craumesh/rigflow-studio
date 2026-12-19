package com.ownProject.rigflow.editor.lib.mp3;

import com.ownProject.rigflow.editor.audio.AudioStreamInfo;

public class Mp3MpgLibDecoder {
    private static final int[][] SAMPLES_PER_FRAME = new int[][]{{0, 384, 1152, 1152}, {0, 384, 1152, 576}};
    public Mp3MpglibInterface mpglibInterface;

    private int decodeHeadersClipChoice(Mp3MpglibState state, byte[] buffer, int bufferPos, int inputLength, float[] pcmLeft, int pcmLeftPos, float[] pcmRight, int pcmRightPos, Mp3StreamInfo streamInfo, AudioStreamInfo audioInfo, float[] outBuffer, int outSize, Mp3DecodeFunction decoder) {
        streamInfo.isHeaderParsed = false;
        Mp3ProcessedBytes processed = new Mp3ProcessedBytes();
        int status = decoder.decode(state, buffer, bufferPos, inputLength, outBuffer, outSize, processed);
        int processedSamples = processed.byteCount;
        if (state.headerParsed || state.fsizeOld > 0 || state.frameSize > 0) {
            streamInfo.isHeaderParsed = true;
            streamInfo.channels = state.frame.channels;
            streamInfo.sampleRate = Mp3MpglibCommon.freqs[state.frame.samplingFrequency];
            streamInfo.mode = state.frame.mode;
            streamInfo.modeExtension = state.frame.modeExtension;
            streamInfo.frameSize = SAMPLES_PER_FRAME[state.frame.lsf][state.frame.layer];
            if (state.fsizeOld > 0) {
                streamInfo.bitrate = (int)((8 * (4 + state.fsizeOld) * streamInfo.sampleRate) / (1000.0 * streamInfo.frameSize) + 0.5);
            } else if (state.frameSize > 0) {
                streamInfo.bitrate = (int)((8 * (4 + state.frameSize) * streamInfo.sampleRate) / (1000.0 * streamInfo.frameSize) + 0.5);
            } else {
                streamInfo.bitrate = Mp3MpglibCommon.tabsel123[state.frame.lsf][state.frame.layer - 1][state.frame.bitrateIndex];
            }
            if (state.numFrames > 0) {
                streamInfo.totalFrames = state.numFrames;
                streamInfo.sampleCount = streamInfo.frameSize * state.numFrames;
                audioInfo.encoderDelay = state.encDelay;
                audioInfo.encoderPadding = state.encPadding;
            }
        }
        switch (status) {
            case 0:
                switch (state.frame.channels) {
                    case 1: {
                        int leftPos = pcmLeftPos;
                        int readPos = 0;
                        for (int j = 0; j < processedSamples; ++j) {
                            pcmLeft[leftPos++] = outBuffer[readPos++];
                        }
                        break;
                    }
                    case 2: {
                        processedSamples >>= 1;
                        int leftPos = pcmLeftPos;
                        int rightPos = pcmRightPos;
                        int readPos = 0;
                        for (int j = 0; j < processedSamples; ++j) {
                            pcmLeft[leftPos++] = outBuffer[readPos++];
                            pcmRight[rightPos++] = outBuffer[readPos++];
                        }
                        break;
                    }
                    default:
                        processedSamples = -1;
                        assert false;
                        break;
                }
                break;
            case 1:
                processedSamples = 0;
                break;
            case -1:
                processedSamples = -1;
                break;
            default:
                processedSamples = -1;
                assert false;
                break;
        }
        return processedSamples;
    }

    public final Mp3MpglibState initDecoder() {
        return this.mpglibInterface.initDecoder();
    }

    public final int exitDecoder(Mp3MpglibState state) {
        if (state != null) {
            state.chunks.clear();
        }
        return 0;
    }

    public final int decodeHeaders(Mp3MpglibState state, byte[] buffer, int length, float[] pcmLeft, float[] pcmRight, Mp3StreamInfo streamInfo, AudioStreamInfo audioInfo) {
        if (state != null) {
            Mp3FrameDecoder frameDecoder = new Mp3FrameDecoder(this);
            float[] outBuffer = new float[4096];
            return this.decodeHeadersClipChoice(state, buffer, 0, length, pcmLeft, 0, pcmRight, 0, streamInfo, audioInfo, outBuffer, 4096, frameDecoder);
        }
        return -1;
    }
}

