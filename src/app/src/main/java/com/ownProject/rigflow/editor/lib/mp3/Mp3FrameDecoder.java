package com.ownProject.rigflow.editor.lib.mp3;

import com.ownProject.rigflow.editor.app.EditorGlobals;

final class Mp3FrameDecoder implements Mp3DecodeFunction {
    private Mp3MpgLibDecoder mpgLib;

    Mp3FrameDecoder(Mp3MpgLibDecoder owner) {
        this.mpgLib = owner;
    }

    @Override
    public int decode(Mp3MpglibState state, byte[] input, int inputPos, int inputSize, float[] output, int outputSize, Mp3ProcessedBytes processed) {
        Mp3MpglibInterface mpgInterface = this.mpgLib.mpglibInterface;
        if (outputSize < 2304) {
            System.err.printf("hip: Insufficient memory for decoding buffer %d\n", outputSize);
            return -1;
        }
        Mp3DefaultSynthFunction synth = new Mp3DefaultSynthFunction(mpgInterface);
        if (input != null && inputSize != 0) {
            Mp3InputChunk chunk = new Mp3InputChunk();
            chunk.data = new byte[inputSize];
            chunk.size = inputSize;
            EditorGlobals.arrayCopy(input, inputPos, chunk.data, 0, inputSize);
            chunk.pos = 0;
            state.chunks.add(chunk);
            state.bsize += inputSize;
            if (chunk == null) {
                return -1;
            }
        }
        if (!state.headerParsed) {
            int syncOffset;
            if (state.fsizeOld != -1 && !state.syncBitstream) {
                syncOffset = mpgInterface.syncBuffer(state, true);
            } else {
                state.syncBitstream = false;
                syncOffset = mpgInterface.syncBuffer(state, false);
                if (state.bsize < syncOffset + 194) {
                    return 1;
                }
                int vbrFrameBytes = Mp3FrameDecoder.checkVbrHeader(state, mpgInterface, syncOffset);
                int vbrBytes = vbrFrameBytes;
                if (state.vbrHeader) {
                    if (syncOffset + vbrBytes > state.bsize) {
                        return 1;
                    }
                    for (int skipIndex = 0; skipIndex < vbrBytes + syncOffset; ++skipIndex) {
                        mpgInterface.readByte(state);
                    }
                    return 1;
                }
            }
            if (syncOffset < 0) {
                return 1;
            }
            if (syncOffset > 0) {
                System.err.printf("hip: bitstream problem, resyncing skipping %d bytes...\n", syncOffset);
                state.oldFreeFormat = false;
                state.syncBitstream = true;
                int wordOffset = state.wordPointerPos - 512;
                if (wordOffset > 2880) {
                    System.err.printf("hip: wordpointer trashed.  size=%d (%d)  bytes=%d \n", wordOffset, 2880, syncOffset);
                    wordOffset = 0;
                    state.wordPointer = state.bsspace[state.bsnum];
                    state.wordPointerPos = 512;
                }
                for (int excess = wordOffset + syncOffset - 2880; excess > 0; --excess) {
                    --syncOffset;
                    mpgInterface.readByte(state);
                }
                mpgInterface.copyBytes(state, syncOffset, state.wordPointer, state.wordPointerPos);
                state.fsizeOld += syncOffset;
            }
            long header = mpgInterface.readByte(state);
            header <<= 8;
            header |= (long)mpgInterface.readByte(state);
            header <<= 8;
            header |= (long)mpgInterface.readByte(state);
            header <<= 8;
            state.header = header |= (long)mpgInterface.readByte(state);
            Mp3MpglibCommon common = mpgInterface.common;
            Mp3FrameParams frame = state.frame;
            header = state.header;
            if ((header & 0x100000L) != 0L) {
                frame.lsf = (header & 0x80000L) != 0L ? 0 : 1;
                frame.isMpeg25 = false;
            } else {
                frame.lsf = 1;
                frame.isMpeg25 = true;
            }
            frame.layer = (int)(4L - (header >> 17 & 3L));
            if ((header >> 10 & 3L) == 3L) {
                throw new RuntimeException("Stream error");
            }
            if (frame.isMpeg25) {
                frame.samplingFrequency = (int)(6L + (header >> 10 & 3L));
            } else {
                frame.samplingFrequency = (int)((header >> 10 & 3L) + (frame.lsf * 3));
            }
            frame.hasErrorProtection = (header >> 16 & 1L) == 0L;
            if (frame.isMpeg25) {
                frame.bitrateIndex = (int)(header >> 12 & 0xFL);
            }
            frame.bitrateIndex = (int)(header >> 12 & 0xFL);
            frame.padding = (int)(header >> 9 & 1L);
            frame.extension = (int)(header >> 8 & 1L);
            frame.mode = (int)(header >> 6 & 3L);
            frame.modeExtension = (int)(header >> 4 & 3L);
            frame.copyright = (int)(header >> 3 & 1L);
            frame.original = (int)(header >> 2 & 1L);
            frame.emphasis = (int)(header & 3L);
            frame.channels = frame.mode == 3 ? 1 : 2;
            switch (frame.layer) {
                case 1:
                    frame.frameSize = Mp3MpglibCommon.tabsel123[frame.lsf][0][frame.bitrateIndex] * 12000;
                    frame.frameSize /= Mp3MpglibCommon.freqs[frame.samplingFrequency];
                    frame.frameSize = (frame.frameSize + frame.padding << 2) - 4;
                    frame.downSample = 0;
                    frame.downSampleSubbandLimit = 32 >> frame.downSample;
                    break;
                case 2:
                    frame.frameSize = Mp3MpglibCommon.tabsel123[frame.lsf][1][frame.bitrateIndex] * 144000;
                    frame.frameSize /= Mp3MpglibCommon.freqs[frame.samplingFrequency];
                    frame.frameSize += frame.padding - 4;
                    frame.downSample = 0;
                    frame.downSampleSubbandLimit = 32 >> frame.downSample;
                    break;
                case 3:
                    if (frame.frameSize > 4096) {
                        System.err.printf("Frame size too big.\n");
                        frame.frameSize = 4096;
                        break;
                    }
                    if (frame.bitrateIndex == 0) {
                        frame.frameSize = 0;
                        break;
                    }
                    frame.frameSize = Mp3MpglibCommon.tabsel123[frame.lsf][2][frame.bitrateIndex] * 144000;
                    frame.frameSize /= Mp3MpglibCommon.freqs[frame.samplingFrequency] << frame.lsf;
                    frame.frameSize = frame.frameSize + frame.padding - 4;
                    break;
                default:
                    System.err.printf("Sorry, layer %d not supported\n", frame.layer);
            }
            state.headerParsed = true;
            state.frameSize = state.frame.frameSize;
            state.freeFormat = state.frameSize == 0;
            if (state.frame.lsf != 0) {
                state.ssize = state.frame.channels == 1 ? 9 : 17;
            } else {
                state.ssize = state.frame.channels == 1 ? 17 : 32;
            }
            if (state.frame.hasErrorProtection) {
                state.ssize += 2;
            }
            state.bsnum = 1 - state.bsnum;
            state.wordPointer = state.bsspace[state.bsnum];
            state.wordPointerPos = 512;
            state.bitIndex = 0;
            if (state.fsizeOld == -1) {
                return 1;
            }
        }
        if (!state.sideParsed) {
            if (state.frame.layer == 3) {
                if (state.bsize < state.ssize) {
                    return 1;
                }
                mpgInterface.copyBytes(state, state.ssize, state.wordPointer, state.wordPointerPos);
                if (state.frame.hasErrorProtection) {
                    mpgInterface.common.getBits(state, 16);
                }
                int sideBits = mpgInterface.mp3Layer3Decoder.doLayer3SideInfo(state);
                if (sideBits < 0) {
                    sideBits = 0;
                }
                state.dsize = (sideBits + 7) / 8;
            } else {
                if (state.frame.frameSize > state.bsize) {
                    return 1;
                }
                state.dsize = state.frame.frameSize;
                state.ssize = 0;
            }
            state.sideParsed = true;
        }
        int result = 1;
        if (!state.dataParsed) {
            if (state.dsize > state.bsize) {
                return 1;
            }
            mpgInterface.copyBytes(state, state.dsize, state.wordPointer, state.wordPointerPos);
            processed.byteCount = 0;
            switch (state.frame.layer) {
                case 1:
                    if (state.frame.hasErrorProtection) {
                        mpgInterface.common.getBits(state, 16);
                    }
                    mpgInterface.layer1.decodeLayer1(state, output, processed);
                    break;
                case 2:
                    if (state.frame.hasErrorProtection) {
                        mpgInterface.common.getBits(state, 16);
                    }
                    mpgInterface.layer2.decodeLayer2(state, output, processed, synth);
                    break;
                case 3:
                    mpgInterface.mp3Layer3Decoder.doLayer3(state, output, processed, synth);
                    break;
                default:
                    System.err.printf("hip: invalid layer %d\n", state.frame.layer);
            }
            state.wordPointer = state.bsspace[state.bsnum];
            state.wordPointerPos = 512 + state.ssize + state.dsize;
            state.dataParsed = true;
            result = 0;
        }
        if (state.freeFormat) {
            if (state.oldFreeFormat) {
                state.frameSize = state.fsizeOldNoPadding + state.frame.padding;
            } else {
                int nextSync = mpgInterface.syncBuffer(state, true);
                if (nextSync < 0) {
                    return result;
                }
                state.frameSize = nextSync + state.ssize + state.dsize;
                state.fsizeOldNoPadding = state.frameSize - state.frame.padding;
            }
        }
        int remaining = state.frameSize - (state.ssize + state.dsize);
        if (remaining > state.bsize) {
            return result;
        }
        if (remaining > 0) {
            mpgInterface.copyBytes(state, remaining, state.wordPointer, state.wordPointerPos);
            state.wordPointerPos += remaining;
            int used = state.wordPointerPos - 512;
            if (used > 2880) {
                System.err.printf("hip: fatal error.  MAXFRAMESIZE not large enough.\n");
            }
        }
        state.fsizeOld = state.frameSize;
        state.oldFreeFormat = state.freeFormat;
        state.frameSize = 0;
        state.headerParsed = false;
        state.sideParsed = false;
        state.dataParsed = false;
        return result;
    }

    private static int checkVbrHeader(Mp3MpglibState checkState, Mp3MpglibInterface checkInterface, int skipCount) {
        int chunkIndex = 0;
        Mp3InputChunk currentChunk = checkState.chunks.get(chunkIndex);
        byte[] headerBytes = new byte[194];
        int chunkPos = currentChunk.pos;
        int copied = 0;
        while (copied < skipCount) {
            while (chunkPos >= currentChunk.size) {
                if (++chunkIndex == checkState.chunks.size()) {
                    return -1;
                }
                currentChunk = checkState.chunks.get(chunkIndex);
                chunkPos = currentChunk.pos;
            }
            ++chunkPos;
            ++copied;
        }
        copied = 0;
        while (copied < 194) {
            while (chunkPos >= currentChunk.size) {
                if (++chunkIndex == checkState.chunks.size()) {
                    return -1;
                }
                currentChunk = checkState.chunks.get(chunkIndex);
                chunkPos = currentChunk.pos;
            }
            headerBytes[copied] = currentChunk.data[chunkPos];
            ++chunkPos;
            ++copied;
        }
        Mp3XingHeaderData xingData = checkInterface.mp3XingHeader.getVbrTag(headerBytes);
        checkState.vbrHeader = xingData != null;
        if (checkState.vbrHeader) {
            checkState.numFrames = xingData.frames;
            checkState.encDelay = xingData.encoderDelay;
            checkState.encPadding = xingData.encoderPadding;
            return xingData.headerSize < 1 ? 1 : xingData.headerSize;
        } else {
            return 0;
        }
    }
}

