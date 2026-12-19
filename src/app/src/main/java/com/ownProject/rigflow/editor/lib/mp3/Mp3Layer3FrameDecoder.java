package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3Layer3FrameDecoder implements Mp3LayerFrameDecoder {
    private int[] scaleFactorBuffer;
    private int checkSumHuff = 0;
    private int[] quantizedValues;
    private float[][][] requantized;
    private float[][][] stereoSamples;
    private float[] hybridOutput;
    private float[][] previousBlock;
    private float[][] intensityFactors;
    private int[] nonzeroCounts;
    private Mp3Bitstream bitstream;
    private Mp3FrameHeader header;
    private SerializedFieldDictionary leftFilter;
    private SerializedFieldDictionary rightFilter;
    private Mp3PcmSampleBuffer outputBuffer;
    private int whichChannels;
    private Mp3BitReservoir bitReservoir;
    private Mp3Layer3SideInfo sideInfo;
    private Mp3Layer3ScaleFactors[] scaleFactorSets;
    private Mp3Layer3ScaleFactors[] scaleFactors;
    private int maxGranules;
    private int frameStart;
    private int part2Start;
    private int channels;
    private int firstChannel;
    private int lastChannel;
    private int sampleFrequencyIndex;
    private float[] leftSamples = new float[32];
    private float[] rightSamples = new float[32];
    private final int[] newSlen = new int[4];
    private int[] huffmanX = new int[]{0};
    private int[] huffmanY = new int[]{0};
    private int[] huffmanV = new int[]{0};
    private int[] huffmanW = new int[]{0};
    private int[] intensityPositions = new int[576];
    private float[] intensityRatios = new float[576];
    private float[] tsOutCopy = new float[18];
    private float[] rawOutput = new float[36];
    private int frameCounter = 0;
    private static final int[][] slen;
    private static int[] pretab;
    private Mp3ScaleFactorBandIndex[] sfBandIndex;
    private static float[] twoToNegativeHalfPow;
    private static float[] pow43Table;
    private static float[][] ioTable;
    private static float[] tan12;
    private static int[][] reorderTable;
    private static final float[] antialiasCs;
    private static final float[] antialiasCa;
    private static float[][] mdctWindows;
    private static int[][][] nrOfSfbBlock;

    public Mp3Layer3FrameDecoder(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader, SerializedFieldDictionary leftChannelFilter, SerializedFieldDictionary rightChannelFilter, Mp3PcmSampleBuffer buffer, int channelSelection) {
        Mp3HuffmanCodeTable.initHuffmanTables();
        this.quantizedValues = new int[580];
        this.requantized = new float[2][32][18];
        this.stereoSamples = new float[2][32][18];
        this.hybridOutput = new float[576];
        this.previousBlock = new float[2][576];
        this.intensityFactors = new float[2][576];
        this.nonzeroCounts = new int[2];
        this.scaleFactorSets = new Mp3Layer3ScaleFactors[2];
        this.scaleFactorSets[0] = new Mp3Layer3ScaleFactors();
        this.scaleFactorSets[1] = new Mp3Layer3ScaleFactors();
        this.scaleFactors = this.scaleFactorSets;
        this.sfBandIndex = new Mp3ScaleFactorBandIndex[9];
        int[] longBands22050 = new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576};
        int[] shortBands22050 = new int[]{0, 4, 8, 12, 18, 24, 32, 42, 56, 74, 100, 132, 174, 192};
        int[] longBands24000 = new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 114, 136, 162, 194, 232, 278, 330, 394, 464, 540, 576};
        int[] shortBands24000 = new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 136, 180, 192};
        int[] longBands16000 = new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576};
        int[] shortBands16000 = new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 134, 174, 192};
        int[] longBands44100 = new int[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 52, 62, 74, 90, 110, 134, 162, 196, 238, 288, 342, 418, 576};
        int[] shortBands44100 = new int[]{0, 4, 8, 12, 16, 22, 30, 40, 52, 66, 84, 106, 136, 192};
        int[] longBands48000 = new int[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 42, 50, 60, 72, 88, 106, 128, 156, 190, 230, 276, 330, 384, 576};
        int[] shortBands48000 = new int[]{0, 4, 8, 12, 16, 22, 28, 38, 50, 64, 80, 100, 126, 192};
        int[] longBands32000 = new int[]{0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 54, 66, 82, 102, 126, 156, 194, 240, 296, 364, 448, 550, 576};
        int[] shortBands32000 = new int[]{0, 4, 8, 12, 16, 22, 30, 42, 58, 78, 104, 138, 180, 192};
        int[] longBands11025 = new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576};
        int[] shortBands11025 = new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 134, 174, 192};
        int[] longBands12000 = new int[]{0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576};
        int[] shortBands12000 = new int[]{0, 4, 8, 12, 18, 26, 36, 48, 62, 80, 104, 134, 174, 192};
        int[] longBands8000 = new int[]{0, 12, 24, 36, 48, 60, 72, 88, 108, 132, 160, 192, 232, 280, 336, 400, 476, 566, 568, 570, 572, 574, 576};
        int[] shortBands8000 = new int[]{0, 8, 16, 24, 36, 52, 72, 96, 124, 160, 162, 164, 166, 192};
        this.sfBandIndex[0] = new Mp3ScaleFactorBandIndex(longBands22050, shortBands22050);
        this.sfBandIndex[1] = new Mp3ScaleFactorBandIndex(longBands24000, shortBands24000);
        this.sfBandIndex[2] = new Mp3ScaleFactorBandIndex(longBands16000, shortBands16000);
        this.sfBandIndex[3] = new Mp3ScaleFactorBandIndex(longBands44100, shortBands44100);
        this.sfBandIndex[4] = new Mp3ScaleFactorBandIndex(longBands48000, shortBands48000);
        this.sfBandIndex[5] = new Mp3ScaleFactorBandIndex(longBands32000, shortBands32000);
        this.sfBandIndex[6] = new Mp3ScaleFactorBandIndex(longBands11025, shortBands11025);
        this.sfBandIndex[7] = new Mp3ScaleFactorBandIndex(longBands12000, shortBands12000);
        this.sfBandIndex[8] = new Mp3ScaleFactorBandIndex(longBands8000, shortBands8000);
        if (reorderTable == null) {
            reorderTable = new int[9][];
            for (int j = 0; j < 9; ++j) {
                Mp3Layer3FrameDecoder.reorderTable[j] = Mp3Layer3FrameDecoder.buildReorderTable(this.sfBandIndex[j].shortBands);
            }
        }
        longBands22050 = new int[]{0, 6, 11, 16, 21};
        shortBands22050 = new int[]{0, 6, 12};
        new Mp3ScaleFactorTable(this, longBands22050, shortBands22050);
        this.scaleFactorBuffer = new int[54];
        this.bitstream = mp3Bitstream;
        this.header = mp3FrameHeader;
        this.leftFilter = leftChannelFilter;
        this.rightFilter = rightChannelFilter;
        this.outputBuffer = buffer;
        this.whichChannels = channelSelection;
        this.frameStart = 0;
        Mp3FrameHeader modeHeader = this.header;
        this.channels = modeHeader.mode == 3 ? 1 : 2;
        Mp3FrameHeader versionHeader = this.header;
        this.maxGranules = versionHeader.version == 1 ? 2 : 1;
        int frequencyIndex = this.header.sampleFrequency;
        Mp3FrameHeader streamHeader = this.header;
        int versionOffset;
        if (streamHeader.version == 1) {
            versionOffset = 3;
        } else {
            streamHeader = this.header;
            versionOffset = streamHeader.version == 2 ? 6 : 0;
        }
        this.sampleFrequencyIndex = frequencyIndex + versionOffset;
        if (this.channels == 2) {
            switch (this.whichChannels) {
                case 1: 
                case 3:
                    this.lastChannel = 0;
                    this.firstChannel = 0;
                    break;
                case 2:
                    this.lastChannel = 1;
                    this.firstChannel = 1;
                    break;
                default:
                    this.firstChannel = 0;
                    this.lastChannel = 1;
                    break;
            }
        } else {
            this.lastChannel = 0;
            this.firstChannel = 0;
        }
        for (int j = 0; j < 2; ++j) {
            for (int k = 0; k < 576; ++k) {
                this.previousBlock[j][k] = 0.0f;
            }
        }
        this.nonzeroCounts[1] = 576;
        this.nonzeroCounts[0] = 576;
        this.bitReservoir = new Mp3BitReservoir();
        this.sideInfo = new Mp3Layer3SideInfo();
    }

    public void decodeFrame() {
        int ch;
        int gr;
        int slotCount = this.header.slotCount;
        readSideInfo: {
            if (this.header.getVersion() == 1) {
                this.sideInfo.mainDataBegin = this.bitstream.getBits(9);
                this.sideInfo.privateBits = this.channels == 1 ? this.bitstream.getBits(5) : this.bitstream.getBits(3);
                for (ch = 0; ch < this.channels; ++ch) {
                    this.sideInfo.channelInfos[ch].scfsi[0] = this.bitstream.getBits(1);
                    this.sideInfo.channelInfos[ch].scfsi[1] = this.bitstream.getBits(1);
                    this.sideInfo.channelInfos[ch].scfsi[2] = this.bitstream.getBits(1);
                    this.sideInfo.channelInfos[ch].scfsi[3] = this.bitstream.getBits(1);
                }
                for (gr = 0; gr < 2; ++gr) {
                    for (ch = 0; ch < this.channels; ++ch) {
                        this.sideInfo.channelInfos[ch].granules[gr].part23Length = this.bitstream.getBits(12);
                        this.sideInfo.channelInfos[ch].granules[gr].bigValues = this.bitstream.getBits(9);
                        this.sideInfo.channelInfos[ch].granules[gr].globalGain = this.bitstream.getBits(8);
                        this.sideInfo.channelInfos[ch].granules[gr].scalefacCompress = this.bitstream.getBits(4);
                        this.sideInfo.channelInfos[ch].granules[gr].windowSwitchingFlag = this.bitstream.getBits(1);
                        if (this.sideInfo.channelInfos[ch].granules[gr].windowSwitchingFlag != 0) {
                            this.sideInfo.channelInfos[ch].granules[gr].blockType = this.bitstream.getBits(2);
                            this.sideInfo.channelInfos[ch].granules[gr].mixedBlockFlag = this.bitstream.getBits(1);
                            this.sideInfo.channelInfos[ch].granules[gr].tableSelect[0] = this.bitstream.getBits(5);
                            this.sideInfo.channelInfos[ch].granules[gr].tableSelect[1] = this.bitstream.getBits(5);
                            this.sideInfo.channelInfos[ch].granules[gr].subblockGain[0] = this.bitstream.getBits(3);
                            this.sideInfo.channelInfos[ch].granules[gr].subblockGain[1] = this.bitstream.getBits(3);
                            this.sideInfo.channelInfos[ch].granules[gr].subblockGain[2] = this.bitstream.getBits(3);
                            if (this.sideInfo.channelInfos[ch].granules[gr].blockType == 0) {
                                break readSideInfo;
                            }
                            this.sideInfo.channelInfos[ch].granules[gr].region0Count = this.sideInfo.channelInfos[ch].granules[gr].blockType == 2 && this.sideInfo.channelInfos[ch].granules[gr].mixedBlockFlag == 0 ? 8 : 7;
                            this.sideInfo.channelInfos[ch].granules[gr].region1Count = 20 - this.sideInfo.channelInfos[ch].granules[gr].region0Count;
                        } else {
                            this.sideInfo.channelInfos[ch].granules[gr].tableSelect[0] = this.bitstream.getBits(5);
                            this.sideInfo.channelInfos[ch].granules[gr].tableSelect[1] = this.bitstream.getBits(5);
                            this.sideInfo.channelInfos[ch].granules[gr].tableSelect[2] = this.bitstream.getBits(5);
                            this.sideInfo.channelInfos[ch].granules[gr].region0Count = this.bitstream.getBits(4);
                            this.sideInfo.channelInfos[ch].granules[gr].region1Count = this.bitstream.getBits(3);
                            this.sideInfo.channelInfos[ch].granules[gr].blockType = 0;
                        }
                        this.sideInfo.channelInfos[ch].granules[gr].preflag = this.bitstream.getBits(1);
                        this.sideInfo.channelInfos[ch].granules[gr].scalefacScale = this.bitstream.getBits(1);
                        this.sideInfo.channelInfos[ch].granules[gr].count1TableSelect = this.bitstream.getBits(1);
                    }
                }
            } else {
                this.sideInfo.mainDataBegin = this.bitstream.getBits(8);
                this.sideInfo.privateBits = this.channels == 1 ? this.bitstream.getBits(1) : this.bitstream.getBits(2);
                for (ch = 0; ch < this.channels; ++ch) {
                    this.sideInfo.channelInfos[ch].granules[0].part23Length = this.bitstream.getBits(12);
                    this.sideInfo.channelInfos[ch].granules[0].bigValues = this.bitstream.getBits(9);
                    this.sideInfo.channelInfos[ch].granules[0].globalGain = this.bitstream.getBits(8);
                    this.sideInfo.channelInfos[ch].granules[0].scalefacCompress = this.bitstream.getBits(9);
                    this.sideInfo.channelInfos[ch].granules[0].windowSwitchingFlag = this.bitstream.getBits(1);
                    if (this.sideInfo.channelInfos[ch].granules[0].windowSwitchingFlag != 0) {
                        this.sideInfo.channelInfos[ch].granules[0].blockType = this.bitstream.getBits(2);
                        this.sideInfo.channelInfos[ch].granules[0].mixedBlockFlag = this.bitstream.getBits(1);
                        this.sideInfo.channelInfos[ch].granules[0].tableSelect[0] = this.bitstream.getBits(5);
                        this.sideInfo.channelInfos[ch].granules[0].tableSelect[1] = this.bitstream.getBits(5);
                        this.sideInfo.channelInfos[ch].granules[0].subblockGain[0] = this.bitstream.getBits(3);
                        this.sideInfo.channelInfos[ch].granules[0].subblockGain[1] = this.bitstream.getBits(3);
                        this.sideInfo.channelInfos[ch].granules[0].subblockGain[2] = this.bitstream.getBits(3);
                        if (this.sideInfo.channelInfos[ch].granules[0].blockType == 0) {
                            break readSideInfo;
                        }
                        if (this.sideInfo.channelInfos[ch].granules[0].blockType == 2 && this.sideInfo.channelInfos[ch].granules[0].mixedBlockFlag == 0) {
                            this.sideInfo.channelInfos[ch].granules[0].region0Count = 8;
                        } else {
                            this.sideInfo.channelInfos[ch].granules[0].region0Count = 7;
                            this.sideInfo.channelInfos[ch].granules[0].region1Count = 20 - this.sideInfo.channelInfos[ch].granules[0].region0Count;
                        }
                    } else {
                        this.sideInfo.channelInfos[ch].granules[0].tableSelect[0] = this.bitstream.getBits(5);
                        this.sideInfo.channelInfos[ch].granules[0].tableSelect[1] = this.bitstream.getBits(5);
                        this.sideInfo.channelInfos[ch].granules[0].tableSelect[2] = this.bitstream.getBits(5);
                        this.sideInfo.channelInfos[ch].granules[0].region0Count = this.bitstream.getBits(4);
                        this.sideInfo.channelInfos[ch].granules[0].region1Count = this.bitstream.getBits(3);
                        this.sideInfo.channelInfos[ch].granules[0].blockType = 0;
                    }
                    this.sideInfo.channelInfos[ch].granules[0].scalefacScale = this.bitstream.getBits(1);
                    this.sideInfo.channelInfos[ch].granules[0].count1TableSelect = this.bitstream.getBits(1);
                }
            }
        }
        for (int slot = 0; slot < slotCount; ++slot) {
            int value = this.bitstream.getBits(8);
            Mp3BitReservoir bitReservoir = this.bitReservoir;
            int writeOffset = bitReservoir.writeOffset;
            bitReservoir.buffer[writeOffset++] = value & 0x80;
            bitReservoir.buffer[writeOffset++] = value & 0x40;
            bitReservoir.buffer[writeOffset++] = value & 0x20;
            bitReservoir.buffer[writeOffset++] = value & 0x10;
            bitReservoir.buffer[writeOffset++] = value & 8;
            bitReservoir.buffer[writeOffset++] = value & 4;
            bitReservoir.buffer[writeOffset++] = value & 2;
            bitReservoir.buffer[writeOffset++] = value & 1;
            bitReservoir.writeOffset = writeOffset == 32768 ? 0 : writeOffset;
        }
        int mainDataEnd = this.bitReservoir.getTotalBits() >>> 3;
        int partialBits = this.bitReservoir.getTotalBits() & 7;
        if (partialBits != 0) {
            this.bitReservoir.readBits(8 - partialBits);
            ++mainDataEnd;
        }
        int bytesToDiscard = this.frameStart - mainDataEnd - this.sideInfo.mainDataBegin;
        this.frameStart += slotCount;
        if (bytesToDiscard >= 0) {
            if (mainDataEnd > 4096) {
                this.frameStart -= 4096;
                Mp3BitReservoir reservoir = this.bitReservoir;
                int rewindBits = 4096 << 3;
                reservoir.totalBits -= rewindBits;
                reservoir.readIndex -= rewindBits;
                if (reservoir.readIndex < 0) {
                    reservoir.readIndex += 32768;
                }
            }
            while (bytesToDiscard > 0) {
                this.bitReservoir.readBits(8);
                --bytesToDiscard;
            }
            int channel;
            for (int granule = 0; granule < this.maxGranules; ++granule) {
                for (channel = 0; channel < this.channels; ++channel) {
                    this.part2Start = this.bitReservoir.getTotalBits();
                    int cb;
                    int bufferIndex;
                    int line;
                    int blockTypeNumber;
                    int blockNumber;
                    int region;
                    int bitPosition;
                    int sfb;
                    int cbWidth;
                    int position;
                    int nextBoundary;
                    if (this.header.getVersion() == 1) {
                        gr = granule;
                        ch = channel;
                        Mp3Layer3GranuleInfo granuleInfo = this.sideInfo.channelInfos[ch].granules[gr];
                        nextBoundary = granuleInfo.scalefacCompress;
                        position = slen[0][nextBoundary];
                        cbWidth = slen[1][nextBoundary];
                        if (granuleInfo.windowSwitchingFlag != 0 && granuleInfo.blockType == 2) {
                            if (granuleInfo.mixedBlockFlag != 0) {
                                for (sfb = 0; sfb < 8; ++sfb) {
                                    this.scaleFactors[ch].longFactors[sfb] = this.bitReservoir.readBits(slen[0][granuleInfo.scalefacCompress]);
                                }
                                for (sfb = 3; sfb < 6; ++sfb) {
                                    for (bitPosition = 0; bitPosition < 3; ++bitPosition) {
                                        this.scaleFactors[ch].shortFactors[bitPosition][sfb] = this.bitReservoir.readBits(slen[0][granuleInfo.scalefacCompress]);
                                    }
                                }
                                for (sfb = 6; sfb < 12; ++sfb) {
                                    for (bitPosition = 0; bitPosition < 3; ++bitPosition) {
                                        this.scaleFactors[ch].shortFactors[bitPosition][sfb] = this.bitReservoir.readBits(slen[1][granuleInfo.scalefacCompress]);
                                    }
                                }
                                sfb = 12;
                                for (bitPosition = 0; bitPosition < 3; ++bitPosition) {
                                    this.scaleFactors[ch].shortFactors[bitPosition][sfb] = 0;
                                }
                            } else {
                                this.scaleFactors[ch].shortFactors[0][0] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[1][0] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[2][0] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[0][1] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[1][1] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[2][1] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[0][2] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[1][2] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[2][2] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[0][3] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[1][3] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[2][3] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[0][4] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[1][4] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[2][4] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[0][5] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[1][5] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[2][5] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].shortFactors[0][6] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[1][6] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[2][6] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[0][7] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[1][7] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[2][7] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[0][8] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[1][8] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[2][8] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[0][9] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[1][9] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[2][9] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[0][10] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[1][10] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[2][10] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[0][11] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[1][11] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[2][11] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].shortFactors[0][12] = 0;
                                this.scaleFactors[ch].shortFactors[1][12] = 0;
                                this.scaleFactors[ch].shortFactors[2][12] = 0;
                            }
                        } else {
                            if (this.sideInfo.channelInfos[ch].scfsi[0] == 0 || gr == 0) {
                                this.scaleFactors[ch].longFactors[0] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[1] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[2] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[3] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[4] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[5] = this.bitReservoir.readBits(position);
                            }
                            if (this.sideInfo.channelInfos[ch].scfsi[1] == 0 || gr == 0) {
                                this.scaleFactors[ch].longFactors[6] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[7] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[8] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[9] = this.bitReservoir.readBits(position);
                                this.scaleFactors[ch].longFactors[10] = this.bitReservoir.readBits(position);
                            }
                            if (this.sideInfo.channelInfos[ch].scfsi[2] == 0 || gr == 0) {
                                this.scaleFactors[ch].longFactors[11] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[12] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[13] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[14] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[15] = this.bitReservoir.readBits(cbWidth);
                            }
                            if (this.sideInfo.channelInfos[ch].scfsi[3] == 0 || gr == 0) {
                                this.scaleFactors[ch].longFactors[16] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[17] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[18] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[19] = this.bitReservoir.readBits(cbWidth);
                                this.scaleFactors[ch].longFactors[20] = this.bitReservoir.readBits(cbWidth);
                            }
                            this.scaleFactors[ch].longFactors[21] = 0;
                            this.scaleFactors[ch].longFactors[22] = 0;
                        }
                    } else {
                        gr = granule;
                        ch = channel;
                        sfb = 0;
                        Mp3Layer3GranuleInfo lsfGranuleInfo = this.sideInfo.channelInfos[ch].granules[gr];
                        region = gr;
                        cbWidth = ch;
                        int modeExtension = this.header.getModeExtension();
                        blockNumber = 0;
                        Mp3Layer3GranuleInfo lsfInfo = this.sideInfo.channelInfos[cbWidth].granules[region];
                        int scalefacCompress = lsfInfo.scalefacCompress;
                        blockTypeNumber = lsfInfo.blockType == 2 ? (lsfInfo.mixedBlockFlag == 0 ? 1 : (lsfInfo.mixedBlockFlag == 1 ? 2 : 0)) : 0;
                        if (modeExtension != 1 && modeExtension != 3 || cbWidth != 1) {
                            if (scalefacCompress < 400) {
                                this.newSlen[0] = (scalefacCompress >>> 4) / 5;
                                this.newSlen[1] = (scalefacCompress >>> 4) % 5;
                                this.newSlen[2] = (scalefacCompress & 0xF) >>> 2;
                                this.newSlen[3] = scalefacCompress & 3;
                                this.sideInfo.channelInfos[cbWidth].granules[region].preflag = 0;
                                blockNumber = 0;
                            } else if (scalefacCompress < 500) {
                                this.newSlen[0] = (scalefacCompress - 400 >>> 2) / 5;
                                this.newSlen[1] = (scalefacCompress - 400 >>> 2) % 5;
                                this.newSlen[2] = scalefacCompress - 400 & 3;
                                this.newSlen[3] = 0;
                                this.sideInfo.channelInfos[cbWidth].granules[region].preflag = 0;
                                blockNumber = 1;
                            } else if (scalefacCompress < 512) {
                                this.newSlen[0] = (scalefacCompress - 500) / 3;
                                this.newSlen[1] = (scalefacCompress - 500) % 3;
                                this.newSlen[2] = 0;
                                this.newSlen[3] = 0;
                                this.sideInfo.channelInfos[cbWidth].granules[region].preflag = 1;
                                blockNumber = 2;
                            }
                        }
                        if ((modeExtension == 1 || modeExtension == 3) && cbWidth == 1) {
                            line = scalefacCompress >>> 1;
                            if (line < 180) {
                                this.newSlen[0] = line / 36;
                                this.newSlen[1] = line % 36 / 6;
                                this.newSlen[2] = line % 36 % 6;
                                this.newSlen[3] = 0;
                                this.sideInfo.channelInfos[cbWidth].granules[region].preflag = 0;
                                blockNumber = 3;
                            } else if (line < 244) {
                                this.newSlen[0] = (line - 180 & 0x3F) >>> 4;
                                this.newSlen[1] = (line - 180 & 0xF) >>> 2;
                                this.newSlen[2] = line - 180 & 3;
                                this.newSlen[3] = 0;
                                this.sideInfo.channelInfos[cbWidth].granules[region].preflag = 0;
                                blockNumber = 4;
                            } else if (line < 255) {
                                this.newSlen[0] = (line - 244) / 3;
                                this.newSlen[1] = (line - 244) % 3;
                                this.newSlen[2] = 0;
                                this.newSlen[3] = 0;
                                this.sideInfo.channelInfos[cbWidth].granules[region].preflag = 0;
                                blockNumber = 5;
                            }
                        }
                        for (gr = 0; gr < 45; ++gr) {
                            this.scaleFactorBuffer[gr] = 0;
                        }
                        bufferIndex = 0;
                        for (gr = 0; gr < 4; ++gr) {
                            for (int j = 0; j < nrOfSfbBlock[blockNumber][blockTypeNumber][gr]; ++j) {
                                this.scaleFactorBuffer[bufferIndex] = this.newSlen[gr] == 0 ? 0 : this.bitReservoir.readBits(this.newSlen[gr]);
                                ++bufferIndex;
                            }
                        }
                        if (lsfGranuleInfo.windowSwitchingFlag != 0 && lsfGranuleInfo.blockType == 2) {
                            if (lsfGranuleInfo.mixedBlockFlag != 0) {
                                int sfbIndex;
                                for (sfbIndex = 0; sfbIndex < 8; ++sfbIndex) {
                                    this.scaleFactors[ch].longFactors[sfbIndex] = this.scaleFactorBuffer[sfb];
                                    ++sfb;
                                }
                                for (sfbIndex = 3; sfbIndex < 12; ++sfbIndex) {
                                    for (cb = 0; cb < 3; ++cb) {
                                        this.scaleFactors[ch].shortFactors[cb][sfbIndex] = this.scaleFactorBuffer[sfb];
                                        ++sfb;
                                    }
                                }
                                for (cb = 0; cb < 3; ++cb) {
                                    this.scaleFactors[ch].shortFactors[cb][12] = 0;
                                }
                            } else {
                                for (int j = 0; j < 12; ++j) {
                                    for (cb = 0; cb < 3; ++cb) {
                                        this.scaleFactors[ch].shortFactors[cb][j] = this.scaleFactorBuffer[sfb];
                                        ++sfb;
                                    }
                                }
                                for (cb = 0; cb < 3; ++cb) {
                                    this.scaleFactors[ch].shortFactors[cb][12] = 0;
                                }
                            }
                        } else {
                            for (int j = 0; j < 21; ++j) {
                                this.scaleFactors[ch].longFactors[j] = this.scaleFactorBuffer[sfb];
                                ++sfb;
                            }
                            this.scaleFactors[ch].longFactors[21] = 0;
                            this.scaleFactors[ch].longFactors[22] = 0;
                        }
                    }
                    gr = granule;
                    ch = channel;
                    this.huffmanX[0] = 0;
                    this.huffmanY[0] = 0;
                    this.huffmanV[0] = 0;
                    this.huffmanW[0] = 0;
                    sfb = this.part2Start + this.sideInfo.channelInfos[ch].granules[gr].part23Length;
                    if (this.sideInfo.channelInfos[ch].granules[gr].windowSwitchingFlag != 0 && this.sideInfo.channelInfos[ch].granules[gr].blockType == 2) {
                        cb = this.sampleFrequencyIndex == 8 ? 72 : 36;
                        nextBoundary = 576;
                    } else {
                        cbWidth = this.sideInfo.channelInfos[ch].granules[gr].region0Count + 1;
                        region = cbWidth + this.sideInfo.channelInfos[ch].granules[gr].region1Count + 1;
                        if (region > this.sfBandIndex[this.sampleFrequencyIndex].longBands.length - 1) {
                            region = this.sfBandIndex[this.sampleFrequencyIndex].longBands.length - 1;
                        }
                        cb = this.sfBandIndex[this.sampleFrequencyIndex].longBands[cbWidth];
                        nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].longBands[region];
                    }
                    position = 0;
                    for (line = 0; line < this.sideInfo.channelInfos[ch].granules[gr].bigValues << 1; line += 2) {
                        Mp3HuffmanCodeTable huffmanTable = line < cb ? Mp3HuffmanCodeTable.tables[this.sideInfo.channelInfos[ch].granules[gr].tableSelect[0]] : (line < nextBoundary ? Mp3HuffmanCodeTable.tables[this.sideInfo.channelInfos[ch].granules[gr].tableSelect[1]] : Mp3HuffmanCodeTable.tables[this.sideInfo.channelInfos[ch].granules[gr].tableSelect[2]]);
                        Mp3HuffmanCodeTable.huffmanDecode(huffmanTable, this.huffmanX, this.huffmanY, this.huffmanV, this.huffmanW, this.bitReservoir);
                        this.quantizedValues[position++] = this.huffmanX[0];
                        this.quantizedValues[position++] = this.huffmanY[0];
                        this.checkSumHuff = this.checkSumHuff + this.huffmanX[0] + this.huffmanY[0];
                    }
                    Mp3HuffmanCodeTable count1Table = Mp3HuffmanCodeTable.tables[this.sideInfo.channelInfos[ch].granules[gr].count1TableSelect + 32];
                    bitPosition = this.bitReservoir.getTotalBits();
                    while (bitPosition < sfb && position < 576) {
                        Mp3HuffmanCodeTable.huffmanDecode(count1Table, this.huffmanX, this.huffmanY, this.huffmanV, this.huffmanW, this.bitReservoir);
                        this.quantizedValues[position++] = this.huffmanV[0];
                        this.quantizedValues[position++] = this.huffmanW[0];
                        this.quantizedValues[position++] = this.huffmanX[0];
                        this.quantizedValues[position++] = this.huffmanY[0];
                        this.checkSumHuff = this.checkSumHuff + this.huffmanV[0] + this.huffmanW[0] + this.huffmanX[0] + this.huffmanY[0];
                        bitPosition = this.bitReservoir.getTotalBits();
                    }
                    if (bitPosition > sfb) {
                        bufferIndex = bitPosition - sfb;
                        Mp3BitReservoir rewindReservoir = this.bitReservoir;
                        rewindReservoir.totalBits -= bufferIndex;
                        rewindReservoir.readIndex -= bufferIndex;
                        if (rewindReservoir.readIndex < 0) {
                            rewindReservoir.readIndex += 32768;
                        }
                        position -= 4;
                    }
                    bitPosition = this.bitReservoir.getTotalBits();
                    if (bitPosition < sfb) {
                        this.bitReservoir.readBits(sfb - bitPosition);
                    }
                    this.nonzeroCounts[ch] = position < 576 ? position : 576;
                    if (position < 0) {
                        position = 0;
                    }
                    while (position < 576) {
                        this.quantizedValues[position] = 0;
                        ++position;
                    }
                    sfb = granule;
                    gr = channel;
                    float[][] channelSamples = this.requantized[channel];
                    Mp3Layer3GranuleInfo dequantInfo = this.sideInfo.channelInfos[gr].granules[sfb];
                    cb = 0;
                    position = 0;
                    cbWidth = 0;
                    region = 0;
                    if (dequantInfo.windowSwitchingFlag != 0 && dequantInfo.blockType == 2) {
                        if (dequantInfo.mixedBlockFlag != 0) {
                            nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].longBands[1];
                        } else {
                            cbWidth = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[1];
                            nextBoundary = (cbWidth << 2) - cbWidth;
                            position = 0;
                        }
                    } else {
                        nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].longBands[1];
                    }
                    float globalGain = (float)Math.pow(2.0, 0.25 * (dequantInfo.globalGain - 210.0));
                    for (line = 0; line < this.nonzeroCounts[gr]; ++line) {
                        blockTypeNumber = line % 18;
                        blockNumber = (line - blockTypeNumber) / 18;
                        if (this.quantizedValues[line] == 0) {
                            channelSamples[blockNumber][blockTypeNumber] = 0.0f;
                            continue;
                        }
                        int quantized = this.quantizedValues[line];
                        if (quantized < pow43Table.length) {
                            if (this.quantizedValues[line] > 0) {
                                channelSamples[blockNumber][blockTypeNumber] = globalGain * pow43Table[quantized];
                                continue;
                            }
                            if (-quantized < pow43Table.length) {
                                channelSamples[blockNumber][blockTypeNumber] = -globalGain * pow43Table[-quantized];
                                continue;
                            }
                            channelSamples[blockNumber][blockTypeNumber] = -globalGain * (float)Math.pow(-quantized, 1.3333333333333333);
                            continue;
                        }
                        channelSamples[blockNumber][blockTypeNumber] = this.quantizedValues[line] > 0 ? globalGain * (float)Math.pow(quantized, 1.3333333333333333) : -globalGain * (float)Math.pow(-quantized, 1.3333333333333333);
                    }
                    for (line = 0; line < this.nonzeroCounts[gr]; ++line) {
                        blockTypeNumber = line % 18;
                        blockNumber = (line - blockTypeNumber) / 18;
                        if (region == nextBoundary) {
                            if (dequantInfo.windowSwitchingFlag != 0 && dequantInfo.blockType == 2) {
                                if (dequantInfo.mixedBlockFlag != 0) {
                                    if (region == this.sfBandIndex[this.sampleFrequencyIndex].longBands[8]) {
                                        nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[4];
                                        nextBoundary = (nextBoundary << 2) - nextBoundary;
                                        cb = 3;
                                        cbWidth = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[4] - this.sfBandIndex[this.sampleFrequencyIndex].shortBands[3];
                                        position = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[3];
                                        position = (position << 2) - position;
                                    } else if (region < this.sfBandIndex[this.sampleFrequencyIndex].longBands[8]) {
                                        nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].longBands[++cb + 1];
                                    } else {
                                        nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[++cb + 1];
                                        nextBoundary = (nextBoundary << 2) - nextBoundary;
                                        position = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[cb];
                                        cbWidth = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[cb + 1] - position;
                                        position = (position << 2) - position;
                                    }
                                } else {
                                    nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[++cb + 1];
                                    nextBoundary = (nextBoundary << 2) - nextBoundary;
                                    position = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[cb];
                                    cbWidth = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[cb + 1] - position;
                                    position = (position << 2) - position;
                                }
                            } else {
                                nextBoundary = this.sfBandIndex[this.sampleFrequencyIndex].longBands[++cb + 1];
                            }
                        }
                        int scaleIndex;
                        if (dequantInfo.windowSwitchingFlag != 0 && (dequantInfo.blockType == 2 && dequantInfo.mixedBlockFlag == 0 || dequantInfo.blockType == 2 && dequantInfo.mixedBlockFlag != 0 && line >= 36)) {
                            int window = (region - position) / cbWidth;
                            scaleIndex = this.scaleFactors[gr].shortFactors[window][cb] << dequantInfo.scalefacScale;
                            float[] windowRow = channelSamples[blockNumber];
                            int windowSs = blockTypeNumber;
                            windowRow[windowSs] = windowRow[windowSs] * twoToNegativeHalfPow[scaleIndex += dequantInfo.subblockGain[window] << 2];
                        } else {
                            scaleIndex = this.scaleFactors[gr].longFactors[cb];
                            if (dequantInfo.preflag != 0) {
                                scaleIndex += pretab[cb];
                            }
                            float[] longRow = channelSamples[blockNumber];
                            int longSs = blockTypeNumber;
                            longRow[longSs] = longRow[longSs] * twoToNegativeHalfPow[scaleIndex <<= dequantInfo.scalefacScale];
                        }
                        ++region;
                    }
                    for (line = this.nonzeroCounts[gr]; line < 576; ++line) {
                        blockTypeNumber = line % 18;
                        blockNumber = (line - blockTypeNumber) / 18;
                        if (blockTypeNumber < 0) {
                            blockTypeNumber = 0;
                        }
                        if (blockNumber < 0) {
                            blockNumber = 0;
                        }
                        channelSamples[blockNumber][blockTypeNumber] = 0.0f;
                    }
                }
                this.stereo(granule);
                if (this.whichChannels == 3 && this.channels > 1) {
                    this.downmix();
                }
                for (channel = this.firstChannel; channel <= this.lastChannel; ++channel) {
                    this.reorder(this.stereoSamples[channel], channel, granule);
                    this.antialias(channel, granule);
                    this.hybrid(channel, granule);
                    for (gr = 18; gr < 576; gr += 36) {
                        for (int j = 1; j < 18; j += 2) {
                            this.hybridOutput[gr + j] = -this.hybridOutput[gr + j];
                        }
                    }
                    int ss;
                    if (channel == 0 || this.whichChannels == 2) {
                        for (ss = 0; ss < 18; ++ss) {
                            ch = 0;
                            for (gr = 0; gr < 576; gr += 18) {
                                this.leftSamples[ch] = this.hybridOutput[gr + ss];
                                ++ch;
                            }
                            this.leftFilter.inputSamples(this.leftSamples);
                            this.leftFilter.calculatePcmSamples(this.outputBuffer);
                        }
                        continue;
                    }
                    for (ss = 0; ss < 18; ++ss) {
                        ch = 0;
                        for (gr = 0; gr < 576; gr += 18) {
                            this.rightSamples[ch] = this.hybridOutput[gr + ss];
                            ++ch;
                        }
                        this.rightFilter.inputSamples(this.rightSamples);
                        this.rightFilter.calculatePcmSamples(this.outputBuffer);
                    }
                }
            }
            ++this.frameCounter;
        }
    }

    private void computeIntensityStereoFactors(int intensityPosition, int ioType, int sampleIndex) {
        if (intensityPosition == 0) {
            this.intensityFactors[0][sampleIndex] = 1.0f;
            this.intensityFactors[1][sampleIndex] = 1.0f;
        } else if ((intensityPosition & 1) != 0) {
            this.intensityFactors[0][sampleIndex] = ioTable[ioType][intensityPosition + 1 >>> 1];
            this.intensityFactors[1][sampleIndex] = 1.0f;
        } else {
            this.intensityFactors[0][sampleIndex] = 1.0f;
            this.intensityFactors[1][sampleIndex] = ioTable[ioType][intensityPosition >>> 1];
        }
    }

    private void reorder(float[][] xr, int channel, int granule) {
        Mp3Layer3GranuleInfo granuleInfo = this.sideInfo.channelInfos[channel].granules[granule];
        if (granuleInfo.windowSwitchingFlag != 0 && granuleInfo.blockType == 2) {
            for (int index = 0; index < 576; ++index) {
                this.hybridOutput[index] = 0.0f;
            }
            if (granuleInfo.mixedBlockFlag != 0) {
                for (int index = 0; index < 36; ++index) {
                    int remainder = index % 18;
                    int quotient = (index - remainder) / 18;
                    this.hybridOutput[index] = xr[quotient][remainder];
                }
                for (int sfb = 3; sfb < 13; ++sfb) {
                    int sfbStart = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb];
                    int sfbLines = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb + 1] - sfbStart;
                    int sfbStart3 = (sfbStart << 2) - sfbStart;
                    for (int freq = 0, freq3 = 0; freq < sfbLines; ++freq, freq3 += 3) {
                        int srcLine = sfbStart3 + freq;
                        int desLine = sfbStart3 + freq3;
                        int srcRemainder = srcLine % 18;
                        int srcQuotient = (srcLine - srcRemainder) / 18;
                        this.hybridOutput[desLine] = xr[srcQuotient][srcRemainder];
                        srcLine += sfbLines;
                        srcRemainder = srcLine % 18;
                        srcQuotient = (srcLine - srcRemainder) / 18;
                        this.hybridOutput[++desLine] = xr[srcQuotient][srcRemainder];
                        srcLine += sfbLines;
                        srcRemainder = srcLine % 18;
                        srcQuotient = (srcLine - srcRemainder) / 18;
                        this.hybridOutput[++desLine] = xr[srcQuotient][srcRemainder];
                    }
                }
            } else {
                for (int index = 0; index < 576; ++index) {
                    int reorderedLine = reorderTable[this.sampleFrequencyIndex][index];
                    int reorderedRemainder = reorderedLine % 18;
                    int reorderedQuotient = (reorderedLine - reorderedRemainder) / 18;
                    this.hybridOutput[index] = xr[reorderedQuotient][reorderedRemainder];
                }
            }
        } else {
            for (int j = 0; j < 576; ++j) {
                int longRemainder = j % 18;
                int longQuotient = (j - longRemainder) / 18;
                this.hybridOutput[j] = xr[longQuotient][longRemainder];
            }
        }
    }

    private void stereo(int granule) {
        if (this.channels == 1) {

            for (int sb = 0; sb < 32; ++sb) {
                for (int ss = 0; ss < 18; ss += 3) {
                    this.stereoSamples[0][sb][ss] = this.requantized[0][sb][ss];
                    this.stereoSamples[0][sb][ss + 1] = this.requantized[0][sb][ss + 1];
                    this.stereoSamples[0][sb][ss + 2] = this.requantized[0][sb][ss + 2];
                }
            }
        } else {
            Mp3Layer3GranuleInfo granuleInfo = this.sideInfo.channelInfos[0].granules[granule];
            Mp3FrameHeader frameHeader = this.header;
            int sfb = frameHeader.modeExtension;
            frameHeader = this.header;
            boolean msStereo = frameHeader.mode == 1 && (sfb & 2) != 0;
            frameHeader = this.header;
            boolean intensityStereo = frameHeader.mode == 1 && (sfb & 1) != 0;
            frameHeader = this.header;
            boolean isLowSamplingFrequency;
            if (frameHeader.version == 0 || (frameHeader = this.header).version == 2) {
            isLowSamplingFrequency = true;
        } else {
            isLowSamplingFrequency = false;
        }
            boolean lsf = isLowSamplingFrequency;
            int ioType = granuleInfo.scalefacCompress & 1;
            int sampleIndex;
            for (sampleIndex = 0; sampleIndex < 576; ++sampleIndex) {
            this.intensityPositions[sampleIndex] = 7;
            this.intensityRatios[sampleIndex] = 0.0f;
        }
            if (intensityStereo) {
            if (granuleInfo.windowSwitchingFlag != 0 && granuleInfo.blockType == 2) {
                int maxSfb;
                int window;
                if (granuleInfo.mixedBlockFlag != 0) {
                    maxSfb = 0;
                    for (window = 0; window < 3; ++window) {
                        int sfbCount = 2;
                        for (sfb = 12; sfb >= 3; --sfb) {
                            sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb];
                            int lines = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb + 1] - sampleIndex;
                            sampleIndex = (sampleIndex << 2) - sampleIndex + (window + 1) * lines - 1;
                            while (lines > 0) {
                                if (this.requantized[1][sampleIndex / 18][sampleIndex % 18] != 0.0f) {
                                    sfbCount = sfb;
                                    sfb = -10;
                                    lines = -10;
                                }
                                --lines;
                                --sampleIndex;
                            }
                        }
                        sfb = sfbCount + 1;
                        if (sfb > maxSfb) {
                            maxSfb = sfb;
                        }
                        while (sfb < 12) {
                            sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb];
                            int lineCount = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb + 1] - sampleIndex;
                            sampleIndex = (sampleIndex << 2) - sampleIndex + window * lineCount;
                            while (lineCount > 0) {
                                this.intensityPositions[sampleIndex] = this.scaleFactors[1].shortFactors[window][sfb];
                                if (this.intensityPositions[sampleIndex] != 7) {
                                    if (lsf) {
                                        this.computeIntensityStereoFactors(this.intensityPositions[sampleIndex], ioType, sampleIndex);
                                    } else {
                                        this.intensityRatios[sampleIndex] = Mp3Layer3FrameDecoder.tan12[this.intensityPositions[sampleIndex]];
                                    }
                                }
                                ++sampleIndex;
                                --lineCount;
                            }
                            ++sfb;
                        }
                        sfb = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[10];
                        int copyLines = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[11] - sfb;
                        sfb = (sfb << 2) - sfb + window * copyLines;
                        sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[11];
                        copyLines = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[12] - sampleIndex;
                        sampleIndex = (sampleIndex << 2) - sampleIndex + window * copyLines;
                        while (copyLines > 0) {
                            this.intensityPositions[sampleIndex] = this.intensityPositions[sfb];
                            if (lsf) {
                                this.intensityFactors[0][sampleIndex] = this.intensityFactors[0][sfb];
                                this.intensityFactors[1][sampleIndex] = this.intensityFactors[1][sfb];
                            } else {
                                this.intensityRatios[sampleIndex] = this.intensityRatios[sfb];
                            }
                            ++sampleIndex;
                            --copyLines;
                        }
                    }
                    if (maxSfb <= 3) {
                        sampleIndex = 2;
                        sfb = 17;
                        int lastNonzeroLine = -1;
                        while (sampleIndex >= 0) {
                            if (this.requantized[1][sampleIndex][sfb] != 0.0f) {
                                lastNonzeroLine = (sampleIndex << 4) + (sampleIndex << 1) + sfb;
                                sampleIndex = -1;
                                continue;
                            }
                            if (--sfb >= 0) continue;
                            --sampleIndex;
                            sfb = 17;
                        }
                        sampleIndex = 0;
                        while (this.sfBandIndex[this.sampleFrequencyIndex].longBands[sampleIndex] <= lastNonzeroLine) {
                            ++sampleIndex;
                        }
                        sfb = sampleIndex;
                        sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].longBands[sampleIndex];
                        while (sfb < 8) {
                            for (lastNonzeroLine = this.sfBandIndex[this.sampleFrequencyIndex].longBands[sfb + 1] - this.sfBandIndex[this.sampleFrequencyIndex].longBands[sfb]; lastNonzeroLine > 0; --lastNonzeroLine) {
                                this.intensityPositions[sampleIndex] = this.scaleFactors[1].longFactors[sfb];
                                if (this.intensityPositions[sampleIndex] != 7) {
                                    if (lsf) {
                                        this.computeIntensityStereoFactors(this.intensityPositions[sampleIndex], ioType, sampleIndex);
                                    } else {
                                        this.intensityRatios[sampleIndex] = Mp3Layer3FrameDecoder.tan12[this.intensityPositions[sampleIndex]];
                                    }
                                }
                                ++sampleIndex;
                            }
                            ++sfb;
                        }
                    }
                } else {
                    for (maxSfb = 0; maxSfb < 3; ++maxSfb) {
                        window = -1;
                        for (sfb = 12; sfb >= 0; --sfb) {
                            sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb];
                            int windowLines = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb + 1] - sampleIndex;
                            sampleIndex = (sampleIndex << 2) - sampleIndex + (maxSfb + 1) * windowLines - 1;
                            while (windowLines > 0) {
                                if (this.requantized[1][sampleIndex / 18][sampleIndex % 18] != 0.0f) {
                                    window = sfb;
                                    sfb = -10;
                                    windowLines = -10;
                                }
                                --windowLines;
                                --sampleIndex;
                            }
                        }
                        for (sfb = window + 1; sfb < 12; ++sfb) {
                            sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb];
                            int windowLineCount = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[sfb + 1] - sampleIndex;
                            sampleIndex = (sampleIndex << 2) - sampleIndex + maxSfb * windowLineCount;
                            while (windowLineCount > 0) {
                                this.intensityPositions[sampleIndex] = this.scaleFactors[1].shortFactors[maxSfb][sfb];
                                if (this.intensityPositions[sampleIndex] != 7) {
                                    if (lsf) {
                                        this.computeIntensityStereoFactors(this.intensityPositions[sampleIndex], ioType, sampleIndex);
                                    } else {
                                        this.intensityRatios[sampleIndex] = Mp3Layer3FrameDecoder.tan12[this.intensityPositions[sampleIndex]];
                                    }
                                }
                                ++sampleIndex;
                                --windowLineCount;
                            }
                        }
                        sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[10];
                        window = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[11];
                        int copyLineCount = window - sampleIndex;
                        sfb = (sampleIndex << 2) - sampleIndex + maxSfb * copyLineCount;
                        copyLineCount = this.sfBandIndex[this.sampleFrequencyIndex].shortBands[12] - window;
                        sampleIndex = (window << 2) - window + maxSfb * copyLineCount;
                        for (; copyLineCount > 0; --copyLineCount) {
                            this.intensityPositions[sampleIndex] = this.intensityPositions[sfb];
                            if (lsf) {
                                this.intensityFactors[0][sampleIndex] = this.intensityFactors[0][sfb];
                                this.intensityFactors[1][sampleIndex] = this.intensityFactors[1][sfb];
                            } else {
                                this.intensityRatios[sampleIndex] = this.intensityRatios[sfb];
                            }
                            ++sampleIndex;
                        }
                    }
                }
            } else {
                sampleIndex = 31;
                sfb = 17;
                int lastLongNonzero = 0;
                while (sampleIndex >= 0) {
                    if (this.requantized[1][sampleIndex][sfb] != 0.0f) {
                        lastLongNonzero = (sampleIndex << 4) + (sampleIndex << 1) + sfb;
                        sampleIndex = -1;
                        continue;
                    }
                    if (--sfb >= 0) continue;
                    --sampleIndex;
                    sfb = 17;
                }
                sampleIndex = 0;
                while (this.sfBandIndex[this.sampleFrequencyIndex].longBands[sampleIndex] <= lastLongNonzero) {
                    ++sampleIndex;
                }
                sfb = sampleIndex;
                sampleIndex = this.sfBandIndex[this.sampleFrequencyIndex].longBands[sampleIndex];
                while (sfb < 21) {
                    for (lastLongNonzero = this.sfBandIndex[this.sampleFrequencyIndex].longBands[sfb + 1] - this.sfBandIndex[this.sampleFrequencyIndex].longBands[sfb]; lastLongNonzero > 0; --lastLongNonzero) {
                        this.intensityPositions[sampleIndex] = this.scaleFactors[1].longFactors[sfb];
                        if (this.intensityPositions[sampleIndex] != 7) {
                            if (lsf) {
                                this.computeIntensityStereoFactors(this.intensityPositions[sampleIndex], ioType, sampleIndex);
                            } else {
                                this.intensityRatios[sampleIndex] = Mp3Layer3FrameDecoder.tan12[this.intensityPositions[sampleIndex]];
                            }
                        }
                        ++sampleIndex;
                    }
                    ++sfb;
                }
                sfb = this.sfBandIndex[this.sampleFrequencyIndex].longBands[20];
                for (lastLongNonzero = 576 - this.sfBandIndex[this.sampleFrequencyIndex].longBands[21]; lastLongNonzero > 0 && sampleIndex < 576; ++sampleIndex, --lastLongNonzero) {
                    this.intensityPositions[sampleIndex] = this.intensityPositions[sfb];
                    if (lsf) {
                        this.intensityFactors[0][sampleIndex] = this.intensityFactors[0][sfb];
                        this.intensityFactors[1][sampleIndex] = this.intensityFactors[1][sfb];
                        continue;
                    }
                    this.intensityRatios[sampleIndex] = this.intensityRatios[sfb];
                }
            }
        }
            sampleIndex = 0;
            for (int subband = 0; subband < 32; ++subband) {
            for (sfb = 0; sfb < 18; ++sfb) {
                if (this.intensityPositions[sampleIndex] == 7) {
                    if (msStereo) {
                        this.stereoSamples[0][subband][sfb] = (this.requantized[0][subband][sfb] + this.requantized[1][subband][sfb]) * 0.70710677f;
                        this.stereoSamples[1][subband][sfb] = (this.requantized[0][subband][sfb] - this.requantized[1][subband][sfb]) * 0.70710677f;
                    } else {
                        this.stereoSamples[0][subband][sfb] = this.requantized[0][subband][sfb];
                        this.stereoSamples[1][subband][sfb] = this.requantized[1][subband][sfb];
                    }
                } else if (intensityStereo) {
                    if (lsf) {
                        this.stereoSamples[0][subband][sfb] = this.requantized[0][subband][sfb] * this.intensityFactors[0][sampleIndex];
                        this.stereoSamples[1][subband][sfb] = this.requantized[0][subband][sfb] * this.intensityFactors[1][sampleIndex];
                    } else {
                        this.stereoSamples[1][subband][sfb] = this.requantized[0][subband][sfb] / (1.0f + this.intensityRatios[sampleIndex]);
                        this.stereoSamples[0][subband][sfb] = this.stereoSamples[1][subband][sfb] * this.intensityRatios[sampleIndex];
                    }
                }
                ++sampleIndex;
            }
        }
        }
    }

    private void antialias(int channel, int granule) {
        Mp3Layer3GranuleInfo granuleInfo = this.sideInfo.channelInfos[channel].granules[granule];
        if (granuleInfo.windowSwitchingFlag != 0 && granuleInfo.blockType == 2 && granuleInfo.mixedBlockFlag == 0) {
            return;
        }
        int sbLimit = granuleInfo.windowSwitchingFlag != 0 && granuleInfo.mixedBlockFlag != 0 && granuleInfo.blockType == 2 ? 18 : 558;
        for (int j = 0; j < sbLimit; j += 18) {
            for (int ss = 0; ss < 8; ++ss) {
                int upperIndex = j + 17 - ss;
                int lowerIndex = j + 18 + ss;
                float upper = this.hybridOutput[upperIndex];
                float lower = this.hybridOutput[lowerIndex];
                this.hybridOutput[upperIndex] = upper * antialiasCs[ss] - lower * antialiasCa[ss];
                this.hybridOutput[lowerIndex] = lower * antialiasCs[ss] + upper * antialiasCa[ss];
            }
        }
    }

    private void hybrid(int channel, int granule) {
        Mp3Layer3GranuleInfo granuleInfo = this.sideInfo.channelInfos[channel].granules[granule];
        for (int j = 0; j < 576; j += 18) {
            int blockType = granuleInfo.windowSwitchingFlag != 0 && granuleInfo.mixedBlockFlag != 0 && j < 36 ? 0 : granuleInfo.blockType;
            float[] output = this.hybridOutput;
            int ss;
            for (ss = 0; ss < 18; ++ss) {
                this.tsOutCopy[ss] = output[ss + j];
            }
            this.inverseMdct(this.tsOutCopy, this.rawOutput, blockType);
            for (ss = 0; ss < 18; ++ss) {
                output[ss + j] = this.tsOutCopy[ss];
            }
            float[][] previous = this.previousBlock;
            output[j + 0] = this.rawOutput[0] + previous[channel][j];
            previous[channel][j] = this.rawOutput[18];
            output[j + 1] = this.rawOutput[1] + previous[channel][j + 1];
            previous[channel][j + 1] = this.rawOutput[19];
            output[j + 2] = this.rawOutput[2] + previous[channel][j + 2];
            previous[channel][j + 2] = this.rawOutput[20];
            output[j + 3] = this.rawOutput[3] + previous[channel][j + 3];
            previous[channel][j + 3] = this.rawOutput[21];
            output[j + 4] = this.rawOutput[4] + previous[channel][j + 4];
            previous[channel][j + 4] = this.rawOutput[22];
            output[j + 5] = this.rawOutput[5] + previous[channel][j + 5];
            previous[channel][j + 5] = this.rawOutput[23];
            output[j + 6] = this.rawOutput[6] + previous[channel][j + 6];
            previous[channel][j + 6] = this.rawOutput[24];
            output[j + 7] = this.rawOutput[7] + previous[channel][j + 7];
            previous[channel][j + 7] = this.rawOutput[25];
            output[j + 8] = this.rawOutput[8] + previous[channel][j + 8];
            previous[channel][j + 8] = this.rawOutput[26];
            output[j + 9] = this.rawOutput[9] + previous[channel][j + 9];
            previous[channel][j + 9] = this.rawOutput[27];
            output[j + 10] = this.rawOutput[10] + previous[channel][j + 10];
            previous[channel][j + 10] = this.rawOutput[28];
            output[j + 11] = this.rawOutput[11] + previous[channel][j + 11];
            previous[channel][j + 11] = this.rawOutput[29];
            output[j + 12] = this.rawOutput[12] + previous[channel][j + 12];
            previous[channel][j + 12] = this.rawOutput[30];
            output[j + 13] = this.rawOutput[13] + previous[channel][j + 13];
            previous[channel][j + 13] = this.rawOutput[31];
            output[j + 14] = this.rawOutput[14] + previous[channel][j + 14];
            previous[channel][j + 14] = this.rawOutput[32];
            output[j + 15] = this.rawOutput[15] + previous[channel][j + 15];
            previous[channel][j + 15] = this.rawOutput[33];
            output[j + 16] = this.rawOutput[16] + previous[channel][j + 16];
            previous[channel][j + 16] = this.rawOutput[34];
            output[j + 17] = this.rawOutput[17] + previous[channel][j + 17];
            previous[channel][j + 17] = this.rawOutput[35];
        }
    }

    private void downmix() {
        for (int j = 0; j < 18; ++j) {
            for (int k = 0; k < 18; k += 3) {
                this.stereoSamples[0][j][k] = (this.stereoSamples[0][j][k] + this.stereoSamples[1][j][k]) * 0.5f;
                this.stereoSamples[0][j][k + 1] = (this.stereoSamples[0][j][k + 1] + this.stereoSamples[1][j][k + 1]) * 0.5f;
                this.stereoSamples[0][j][k + 2] = (this.stereoSamples[0][j][k + 2] + this.stereoSamples[1][j][k + 2]) * 0.5f;
            }
        }
    }

    private void inverseMdct(float[] input, float[] output, int blockType) {
        float tmpf11 = 0.0f;
        float tmpf10 = 0.0f;
        float tmpf9 = 0.0f;
        float tmpf8 = 0.0f;
        float tmpf7 = 0.0f;
        float tmpf6 = 0.0f;
        float tmpf5 = 0.0f;
        float tmpf4 = 0.0f;
        float tmpf3 = 0.0f;
        float tmpf2 = 0.0f;
        float tmpf1 = 0.0f;
        float tmpf0 = 0.0f;
        if (blockType == 2) {
            output[0] = 0.0f;
            output[1] = 0.0f;
            output[2] = 0.0f;
            output[3] = 0.0f;
            output[4] = 0.0f;
            output[5] = 0.0f;
            output[6] = 0.0f;
            output[7] = 0.0f;
            output[8] = 0.0f;
            output[9] = 0.0f;
            output[10] = 0.0f;
            output[11] = 0.0f;
            output[12] = 0.0f;
            output[13] = 0.0f;
            output[14] = 0.0f;
            output[15] = 0.0f;
            output[16] = 0.0f;
            output[17] = 0.0f;
            output[18] = 0.0f;
            output[19] = 0.0f;
            output[20] = 0.0f;
            output[21] = 0.0f;
            output[22] = 0.0f;
            output[23] = 0.0f;
            output[24] = 0.0f;
            output[25] = 0.0f;
            output[26] = 0.0f;
            output[27] = 0.0f;
            output[28] = 0.0f;
            output[29] = 0.0f;
            output[30] = 0.0f;
            output[31] = 0.0f;
            output[32] = 0.0f;
            output[33] = 0.0f;
            output[34] = 0.0f;
            output[35] = 0.0f;
            int sixI = 0;
            for (int i = 0; i < 3; ++i) {
                int in15 = i + 15;
                input[in15] = input[in15] + input[i + 12];
                int in12 = i + 12;
                input[in12] = input[in12] + input[i + 9];
                int in9 = i + 9;
                input[in9] = input[in9] + input[i + 6];
                int in6 = i + 6;
                input[in6] = input[in6] + input[i + 3];
                int in3 = i + 3;
                input[in3] = input[in3] + input[i + 0];
                int in15Second = i + 15;
                input[in15Second] = input[in15Second] + input[i + 9];
                int in9Second = i + 9;
                input[in9Second] = input[in9Second] + input[i + 3];
                tmpf6 = input[i + 12] * 0.5f;
                tmpf7 = input[i + 6] * 0.8660254f;
                tmpf8 = input[i + 0] + tmpf6;
                tmpf1 = input[i + 0] - input[i + 12];
                tmpf0 = tmpf8 + tmpf7;
                tmpf2 = tmpf8 - tmpf7;
                tmpf6 = input[i + 15] * 0.5f;
                tmpf7 = input[i + 9] * 0.8660254f;
                tmpf8 = input[i + 3] + tmpf6;
                tmpf4 = input[i + 3] - input[i + 15];
                tmpf5 = tmpf8 + tmpf7;
                tmpf3 = tmpf8 - tmpf7;
                tmpf3 *= 1.9318516f;
                tmpf9 = tmpf0;
                tmpf0 += (tmpf5 *= 0.5176381f);
                tmpf5 = tmpf9 - tmpf5;
                tmpf9 = tmpf1;
                tmpf1 += (tmpf4 *= 0.70710677f);
                tmpf4 = tmpf9 - tmpf4;
                tmpf9 = tmpf2;
                tmpf2 += tmpf3;
                tmpf3 = tmpf9 - tmpf3;
                tmpf0 *= 0.5043145f;
                tmpf1 *= 0.5411961f;
                tmpf2 *= 0.6302362f;
                tmpf3 *= 0.8213398f;
                tmpf4 *= 1.306563f;
                tmpf5 *= 3.830649f;
                tmpf8 = -tmpf0 * 0.7933533f;
                tmpf9 = -tmpf0 * 0.6087614f;
                tmpf7 = -tmpf1 * 0.9238795f;
                tmpf10 = -tmpf1 * 0.38268343f;
                tmpf6 = -tmpf2 * 0.9914449f;
                tmpf11 = -tmpf2 * 0.13052619f;
                tmpf0 = tmpf3;
                tmpf1 = tmpf4 * 0.38268343f;
                tmpf2 = tmpf5 * 0.6087614f;
                tmpf3 = -tmpf5 * 0.7933533f;
                tmpf4 = -tmpf4 * 0.9238795f;
                tmpf5 = -tmpf0 * 0.9914449f;
                int out6 = sixI + 6;
                output[out6] = output[out6] + (tmpf0 *= 0.13052619f);
                int out7 = sixI + 7;
                output[out7] = output[out7] + tmpf1;
                int out8 = sixI + 8;
                output[out8] = output[out8] + tmpf2;
                int out9 = sixI + 9;
                output[out9] = output[out9] + tmpf3;
                int out10 = sixI + 10;
                output[out10] = output[out10] + tmpf4;
                int out11 = sixI + 11;
                output[out11] = output[out11] + tmpf5;
                int out12 = sixI + 12;
                output[out12] = output[out12] + tmpf6;
                int out13 = sixI + 13;
                output[out13] = output[out13] + tmpf7;
                int out14 = sixI + 14;
                output[out14] = output[out14] + tmpf8;
                int out15 = sixI + 15;
                output[out15] = output[out15] + tmpf9;
                int out16 = sixI + 16;
                output[out16] = output[out16] + tmpf10;
                int out17 = sixI + 17;
                output[out17] = output[out17] + tmpf11;
                sixI += 6;
            }
        } else {
            input[17] = input[17] + input[16];
            input[16] = input[16] + input[15];
            input[15] = input[15] + input[14];
            input[14] = input[14] + input[13];
            input[13] = input[13] + input[12];
            input[12] = input[12] + input[11];
            input[11] = input[11] + input[10];
            input[10] = input[10] + input[9];
            input[9] = input[9] + input[8];
            input[8] = input[8] + input[7];
            input[7] = input[7] + input[6];
            input[6] = input[6] + input[5];
            input[5] = input[5] + input[4];
            input[4] = input[4] + input[3];
            input[3] = input[3] + input[2];
            input[2] = input[2] + input[1];
            input[1] = input[1] + input[0];
            input[17] = input[17] + input[15];
            input[15] = input[15] + input[13];
            input[13] = input[13] + input[11];
            input[11] = input[11] + input[9];
            input[9] = input[9] + input[7];
            input[7] = input[7] + input[5];
            input[5] = input[5] + input[3];
            input[3] = input[3] + input[1];
            tmpf0 = input[0] + input[0];
            tmpf1 = tmpf0 + input[12];
            float tmp0 = tmpf1 + input[4] * 1.8793852f + input[8] * 1.5320889f + input[16] * 0.34729636f;
            tmpf7 = tmpf0 + input[4] - input[8] - input[12] - input[12] - input[16];
            tmpf6 = tmpf1 - input[4] * 0.34729636f - input[8] * 1.8793852f + input[16] * 1.5320889f;
            tmpf8 = tmpf1 - input[4] * 1.5320889f + input[8] * 0.34729636f - input[16] * 1.8793852f;
            tmpf9 = input[0] - input[4] + input[8] - input[12] + input[16];
            tmpf0 = input[6] * 1.7320508f;
            float tmp0Prime = input[2] * 1.9696155f + tmpf0 + input[10] * 1.2855753f + input[14] * 0.6840403f;
            tmpf10 = (input[2] - input[10] - input[14]) * 1.7320508f;
            tmpf11 = input[2] * 1.2855753f - tmpf0 - input[10] * 0.6840403f + input[14] * 1.9696155f;
            tmpf5 = input[2] * 0.6840403f - tmpf0 + input[10] * 1.9696155f - input[14] * 1.2855753f;
            tmpf0 = input[1] + input[1];
            tmpf1 = tmpf0 + input[13];
            float tmp0Odd = tmpf1 + input[5] * 1.8793852f + input[9] * 1.5320889f + input[17] * 0.34729636f;
            float tmp1Odd = tmpf0 + input[5] - input[9] - input[13] - input[13] - input[17];
            float tmp2Odd = tmpf1 - input[5] * 0.34729636f - input[9] * 1.8793852f + input[17] * 1.5320889f;
            float tmpf12 = tmpf1 - input[5] * 1.5320889f + input[9] * 0.34729636f - input[17] * 1.8793852f;
            float tmpf13 = (input[1] - input[5] + input[9] - input[13] + input[17]) * 0.70710677f;
            tmpf0 = input[7] * 1.7320508f;
            float tmp0PrimeOdd = input[3] * 1.9696155f + tmpf0 + input[11] * 1.2855753f + input[15] * 0.6840403f;
            float tmp1PrimeOdd = (input[3] - input[11] - input[15]) * 1.7320508f;
            float tmp2PrimeOdd = input[3] * 1.2855753f - tmpf0 - input[11] * 0.6840403f + input[15] * 1.9696155f;
            float tmp3PrimeOdd = input[3] * 0.6840403f - tmpf0 + input[11] * 1.9696155f - input[15] * 1.2855753f;
            float even = tmp0 + tmp0Prime;
            float odd = (tmp0Odd + tmp0PrimeOdd) * 0.5019099f;
            tmpf0 = even + odd;
            float tmpf17 = even - odd;
            even = tmpf7 + tmpf10;
            odd = (tmp1Odd + tmp1PrimeOdd) * 0.5176381f;
            tmpf1 = even + odd;
            float tmpf16 = even - odd;
            even = tmpf6 + tmpf11;
            odd = (tmp2Odd + tmp2PrimeOdd) * 0.55168897f;
            tmpf2 = even + odd;
            float tmpf15 = even - odd;
            even = tmpf8 + tmpf5;
            odd = (tmpf12 + tmp3PrimeOdd) * 0.61038727f;
            tmpf3 = even + odd;
            float tmpf14 = even - odd;
            tmpf4 = tmpf9 + tmpf13;
            tmpf13 = tmpf9 - tmpf13;
            even = tmpf8 - tmpf5;
            odd = (tmpf12 - tmp3PrimeOdd) * 0.8717234f;
            tmpf5 = even + odd;
            tmpf12 = even - odd;
            even = tmpf6 - tmpf11;
            odd = (tmp2Odd - tmp2PrimeOdd) * 1.1831008f;
            tmpf6 = even + odd;
            tmpf11 = even - odd;
            even = tmpf7 - tmpf10;
            odd = (tmp1Odd - tmp1PrimeOdd) * 1.9318516f;
            tmpf7 = even + odd;
            tmpf10 = even - odd;
            even = tmp0 - tmp0Prime;
            odd = (tmp0Odd - tmp0PrimeOdd) * 5.7368565f;
            tmpf8 = even + odd;
            tmpf9 = even - odd;
            float[] windowCoefficients = mdctWindows[blockType];
            output[0] = -tmpf9 * windowCoefficients[0];
            output[1] = -tmpf10 * windowCoefficients[1];
            output[2] = -tmpf11 * windowCoefficients[2];
            output[3] = -tmpf12 * windowCoefficients[3];
            output[4] = -tmpf13 * windowCoefficients[4];
            output[5] = -tmpf14 * windowCoefficients[5];
            output[6] = -tmpf15 * windowCoefficients[6];
            output[7] = -tmpf16 * windowCoefficients[7];
            output[8] = -tmpf17 * windowCoefficients[8];
            output[9] = tmpf17 * windowCoefficients[9];
            output[10] = tmpf16 * windowCoefficients[10];
            output[11] = tmpf15 * windowCoefficients[11];
            output[12] = tmpf14 * windowCoefficients[12];
            output[13] = tmpf13 * windowCoefficients[13];
            output[14] = tmpf12 * windowCoefficients[14];
            output[15] = tmpf11 * windowCoefficients[15];
            output[16] = tmpf10 * windowCoefficients[16];
            output[17] = tmpf9 * windowCoefficients[17];
            output[18] = tmpf8 * windowCoefficients[18];
            output[19] = tmpf7 * windowCoefficients[19];
            output[20] = tmpf6 * windowCoefficients[20];
            output[21] = tmpf5 * windowCoefficients[21];
            output[22] = tmpf4 * windowCoefficients[22];
            output[23] = tmpf3 * windowCoefficients[23];
            output[24] = tmpf2 * windowCoefficients[24];
            output[25] = tmpf1 * windowCoefficients[25];
            output[26] = tmpf0 * windowCoefficients[26];
            output[27] = tmpf0 * windowCoefficients[27];
            output[28] = tmpf1 * windowCoefficients[28];
            output[29] = tmpf2 * windowCoefficients[29];
            output[30] = tmpf3 * windowCoefficients[30];
            output[31] = tmpf4 * windowCoefficients[31];
            output[32] = tmpf5 * windowCoefficients[32];
            output[33] = tmpf6 * windowCoefficients[33];
            output[34] = tmpf7 * windowCoefficients[34];
            output[35] = tmpf8 * windowCoefficients[35];
        }
    }

    private static int[] buildReorderTable(int[] scaleFactorBands) {
        int position = 0;
        int[] table = new int[576];
        for (int j = 0; j < 13; ++j) {
            int bandStart = scaleFactorBands[j];
            int bandEnd = scaleFactorBands[j + 1];
            for (int k = 0; k < 3; ++k) {
                for (int freq = bandStart; freq < bandEnd; ++freq) {
                    table[3 * freq + k] = position++;
                }
            }
        }
        return table;
    }

    static {
        slen = new int[][]{{0, 0, 0, 0, 3, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4}, {0, 1, 2, 3, 0, 1, 2, 3, 1, 2, 3, 1, 2, 3, 2, 3}};
        pretab = new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 3, 3, 3, 2, 0};
        twoToNegativeHalfPow = new float[]{1.0f, 0.70710677f, 0.5f, 0.35355338f, 0.25f, 0.17677669f, 0.125f, 0.088388346f, 0.0625f, 0.044194173f, 0.03125f, 0.022097087f, 0.015625f, 0.011048543f, 0.0078125f, 0.0055242716f, 0.00390625f, 0.0027621358f, 0.001953125f, 0.0013810679f, 9.765625E-4f, 6.9053395E-4f, 4.8828125E-4f, 3.4526698E-4f, 2.4414062E-4f, 1.7263349E-4f, 1.2207031E-4f, 8.6316744E-5f, 6.1035156E-5f, 4.3158372E-5f, 3.0517578E-5f, 2.1579186E-5f, 1.5258789E-5f, 1.0789593E-5f, 7.6293945E-6f, 5.3947965E-6f, 3.8146973E-6f, 2.6973983E-6f, 1.9073486E-6f, 1.3486991E-6f, 9.536743E-7f, 6.7434956E-7f, 4.7683716E-7f, 3.3717478E-7f, 2.3841858E-7f, 1.6858739E-7f, 1.1920929E-7f, 8.4293696E-8f, 5.9604645E-8f, 4.2146848E-8f, 2.9802322E-8f, 2.1073424E-8f, 1.4901161E-8f, 1.0536712E-8f, 7.450581E-9f, 5.268356E-9f, 3.7252903E-9f, 2.634178E-9f, 1.8626451E-9f, 1.317089E-9f, 9.313226E-10f, 6.585445E-10f, 4.656613E-10f, 3.2927225E-10f};
        float[] pow43 = new float[8192];
        int counter = 0;
        while (counter < 8192) {
            int index = counter++;
            pow43[index] = (float)Math.pow(index, 1.3333333333333333);
        }
        pow43Table = pow43;
        ioTable = new float[][]{{1.0f, 0.8408964f, 0.70710677f, 0.59460354f, 0.5f, 0.4204482f, 0.35355338f, 0.29730177f, 0.25f, 0.2102241f, 0.17677669f, 0.14865088f, 0.125f, 0.10511205f, 0.088388346f, 0.07432544f, 0.0625f, 0.052556027f, 0.044194173f, 0.03716272f, 0.03125f, 0.026278013f, 0.022097087f, 0.01858136f, 0.015625f, 0.013139007f, 0.011048543f, 0.00929068f, 0.0078125f, 0.0065695033f, 0.0055242716f, 0.00464534f}, {1.0f, 0.70710677f, 0.5f, 0.35355338f, 0.25f, 0.17677669f, 0.125f, 0.088388346f, 0.0625f, 0.044194173f, 0.03125f, 0.022097087f, 0.015625f, 0.011048543f, 0.0078125f, 0.0055242716f, 0.00390625f, 0.0027621358f, 0.001953125f, 0.0013810679f, 9.765625E-4f, 6.9053395E-4f, 4.8828125E-4f, 3.4526698E-4f, 2.4414062E-4f, 1.7263349E-4f, 1.2207031E-4f, 8.6316744E-5f, 6.1035156E-5f, 4.3158372E-5f, 3.0517578E-5f, 2.1579186E-5f}};
        tan12 = new float[]{0.0f, 0.2679492f, 0.57735026f, 1.0f, 1.7320508f, 3.732051f, 1.0E11f, -3.732051f, -1.7320508f, -1.0f, -0.57735026f, -0.2679492f, 0.0f, 0.2679492f, 0.57735026f, 1.0f};
        antialiasCs = new float[]{0.8574929f, 0.881742f, 0.94962865f, 0.9833146f, 0.9955178f, 0.9991606f, 0.9998992f, 0.99999315f};
        antialiasCa = new float[]{-0.51449573f, -0.47173196f, -0.31337744f, -0.1819132f, -0.09457419f, -0.040965583f, -0.014198569f, -0.0036999746f};
        mdctWindows = new float[][]{{-0.016141215f, -0.05360318f, -0.100707136f, -0.16280818f, -0.5f, -0.38388735f, -0.6206114f, -1.1659756f, -3.8720753f, -4.225629f, -1.519529f, -0.97416484f, -0.73744076f, -1.2071068f, -0.5163616f, -0.45426053f, -0.40715656f, -0.3696946f, -0.3387627f, -0.31242222f, -0.28939587f, -0.26880082f, -0.5f, -0.23251417f, -0.21596715f, -0.20004979f, -0.18449493f, -0.16905846f, -0.15350361f, -0.13758625f, -0.12103922f, -0.20710678f, -0.084752575f, -0.06415752f, -0.041131172f, -0.014790705f}, {-0.016141215f, -0.05360318f, -0.100707136f, -0.16280818f, -0.5f, -0.38388735f, -0.6206114f, -1.1659756f, -3.8720753f, -4.225629f, -1.519529f, -0.97416484f, -0.73744076f, -1.2071068f, -0.5163616f, -0.45426053f, -0.40715656f, -0.3696946f, -0.33908543f, -0.3151181f, -0.29642227f, -0.28184548f, -0.5411961f, -0.2621323f, -0.25387916f, -0.2329629f, -0.19852729f, -0.15233535f, -0.0964964f, -0.03342383f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f}, {-0.0483008f, -0.15715657f, -0.28325045f, -0.42953748f, -1.2071068f, -0.8242648f, -1.1451749f, -1.769529f, -4.5470223f, -3.489053f, -0.7329629f, -0.15076515f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f}, {0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, -0.15076514f, -0.7329629f, -3.489053f, -4.5470223f, -1.769529f, -1.1451749f, -0.8313774f, -1.306563f, -0.54142016f, -0.46528974f, -0.4106699f, -0.3700468f, -0.3387627f, -0.31242222f, -0.28939587f, -0.26880082f, -0.5f, -0.23251417f, -0.21596715f, -0.20004979f, -0.18449493f, -0.16905846f, -0.15350361f, -0.13758625f, -0.12103922f, -0.20710678f, -0.084752575f, -0.06415752f, -0.041131172f, -0.014790705f}};
        nrOfSfbBlock = new int[][][]{new int[][]{{6, 5, 5, 5}, {9, 9, 9, 9}, {6, 9, 9, 9}}, new int[][]{{6, 5, 7, 3}, {9, 9, 12, 6}, {6, 9, 12, 6}}, new int[][]{{11, 10, 0, 0}, {18, 18, 0, 0}, {15, 18, 0, 0}}, new int[][]{{7, 7, 7, 0}, {12, 12, 12, 0}, {6, 15, 12, 0}}, new int[][]{{6, 6, 6, 3}, {12, 9, 9, 6}, {6, 12, 9, 6}}, new int[][]{{8, 8, 5, 0}, {15, 12, 9, 0}, {6, 18, 9, 0}}};
    }

    static final class Mp3Layer3SideInfo {
        public int mainDataBegin = 0;
        public int privateBits = 0;
        public Mp3Layer3ChannelSideInfo[] channelInfos = new Mp3Layer3ChannelSideInfo[2];

        public Mp3Layer3SideInfo() {
            this.channelInfos[0] = new Mp3Layer3ChannelSideInfo();
            this.channelInfos[1] = new Mp3Layer3ChannelSideInfo();
        }

        static final class Mp3Layer3ChannelSideInfo {
            public int[] scfsi = new int[4];
            public Mp3Layer3GranuleInfo[] granules = new Mp3Layer3GranuleInfo[2];

            public Mp3Layer3ChannelSideInfo() {
                this.granules[0] = new Mp3Layer3GranuleInfo();
                this.granules[1] = new Mp3Layer3GranuleInfo();
            }
        }
    }
}
