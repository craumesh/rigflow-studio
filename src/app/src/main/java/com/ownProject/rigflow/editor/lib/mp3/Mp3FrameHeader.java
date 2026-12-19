package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3FrameHeader {
    private static int[][] frequencies = new int[][]{{22050, 24000, 16000, 1}, {44100, 48000, 32000, 1}, {11025, 12000, 8000, 1}};
    int layer;
    private int protectionBit;
    int bitrateIndex;
    private int paddingBit;
    int modeExtension;
    public int version;
    public int mode;
    public int sampleFrequency;
    int subbandCount;
    int intensityStereoBound;
    private double[] vbrTimePerFrame = new double[]{-1.0, 384.0, 1152.0, 1152.0};
    boolean vbr;
    int vbrFrames;
    int vbrScale;
    int vbrBytes;
    byte[] vbrToc;
    private byte syncMode = Mp3Bitstream.initialSync;
    Mp3Crc16 crc;
    public short checksum;
    private int frameSize;
    public int slotCount;
    private static final int[][][] BITRATES = new int[][][]{new int[][]{{0, 32000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 144000, 160000, 176000, 192000, 224000, 256000, 0}, {0, 8000, 16000, 24000, 32000, 40000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 144000, 160000, 0}, {0, 8000, 16000, 24000, 32000, 40000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 144000, 160000, 0}}, new int[][]{{0, 32000, 64000, 96000, 128000, 160000, 192000, 224000, 256000, 288000, 320000, 352000, 384000, 416000, 448000, 0}, {0, 32000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 160000, 192000, 224000, 256000, 320000, 384000, 0}, {0, 32000, 40000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 160000, 192000, 224000, 256000, 320000, 0}}, new int[][]{{0, 32000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 144000, 160000, 176000, 192000, 224000, 256000, 0}, {0, 8000, 16000, 24000, 32000, 40000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 144000, 160000, 0}, {0, 8000, 16000, 24000, 32000, 40000, 48000, 56000, 64000, 80000, 96000, 112000, 128000, 144000, 160000, 0}}};
    private static final String[][][] BITRATE_STRINGS = new String[][][]{{{"free format", "32 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "144 kbit/s", "160 kbit/s", "176 kbit/s", "192 kbit/s", "224 kbit/s", "256 kbit/s", "forbidden"}, {"free format", "8 kbit/s", "16 kbit/s", "24 kbit/s", "32 kbit/s", "40 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "144 kbit/s", "160 kbit/s", "forbidden"}, {"free format", "8 kbit/s", "16 kbit/s", "24 kbit/s", "32 kbit/s", "40 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "144 kbit/s", "160 kbit/s", "forbidden"}}, {{"free format", "32 kbit/s", "64 kbit/s", "96 kbit/s", "128 kbit/s", "160 kbit/s", "192 kbit/s", "224 kbit/s", "256 kbit/s", "288 kbit/s", "320 kbit/s", "352 kbit/s", "384 kbit/s", "416 kbit/s", "448 kbit/s", "forbidden"}, {"free format", "32 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "160 kbit/s", "192 kbit/s", "224 kbit/s", "256 kbit/s", "320 kbit/s", "384 kbit/s", "forbidden"}, {"free format", "32 kbit/s", "40 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "160 kbit/s", "192 kbit/s", "224 kbit/s", "256 kbit/s", "320 kbit/s", "forbidden"}}, {{"free format", "32 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "144 kbit/s", "160 kbit/s", "176 kbit/s", "192 kbit/s", "224 kbit/s", "256 kbit/s", "forbidden"}, {"free format", "8 kbit/s", "16 kbit/s", "24 kbit/s", "32 kbit/s", "40 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "144 kbit/s", "160 kbit/s", "forbidden"}, {"free format", "8 kbit/s", "16 kbit/s", "24 kbit/s", "32 kbit/s", "40 kbit/s", "48 kbit/s", "56 kbit/s", "64 kbit/s", "80 kbit/s", "96 kbit/s", "112 kbit/s", "128 kbit/s", "144 kbit/s", "160 kbit/s", "forbidden"}}};

    Mp3FrameHeader() {
    }

    public String toString() {
        StringBuffer buffer = new StringBuffer(200);
        buffer.append("Layer ");
        String layerText;
        switch (this.layer) {
            case 1:
                layerText = "I";
                break;
            case 2:
                layerText = "II";
                break;
            case 3:
                layerText = "III";
                break;
            default:
                layerText = null;
        }
        buffer.append(layerText);
        buffer.append(" frame ");
        String modeText;
        switch (this.mode) {
            case 0:
                modeText = "Stereo";
                break;
            case 1:
                modeText = "Joint stereo";
                break;
            case 2:
                modeText = "Dual channel";
                break;
            case 3:
                modeText = "Single channel";
                break;
            default:
                modeText = null;
        }
        buffer.append(modeText);
        buffer.append(' ');
        String versionText;
        switch (this.version) {
            case 1:
                versionText = "MPEG-1";
                break;
            case 0:
                versionText = "MPEG-2 LSF";
                break;
            case 2:
                versionText = "MPEG-2.5 LSF";
                break;
            default:
                versionText = null;
        }
        buffer.append(versionText);
        if (this.protectionBit != 0) {
            buffer.append(" no");
        }
        buffer.append(" checksums");
        buffer.append(' ');
        String frequencyText;
        switch (this.sampleFrequency) {
            case 2:
                if (this.version == 1) {
                    frequencyText = "32 kHz";
                    break;
                }
                if (this.version == 0) {
                    frequencyText = "16 kHz";
                    break;
                }
                frequencyText = "8 kHz";
                break;
            case 0:
                if (this.version == 1) {
                    frequencyText = "44.1 kHz";
                    break;
                }
                if (this.version == 0) {
                    frequencyText = "22.05 kHz";
                    break;
                }
                frequencyText = "11.025 kHz";
                break;
            case 1:
                if (this.version == 1) {
                    frequencyText = "48 kHz";
                    break;
                }
                if (this.version == 0) {
                    frequencyText = "24 kHz";
                    break;
                }
                frequencyText = "12 kHz";
                break;
            default:
                frequencyText = null;
        }
        buffer.append(frequencyText);
        buffer.append(',');
        buffer.append(' ');
        String bitrateText;
        if (this.vbr) {
            StringBuilder stringBuilder = new StringBuilder();
            int bitrate;
            if (this.vbr) {
                float vbrBits = this.vbrBytes << 3;
                float msPerFrame;
                if (this.vbr) {
                    double timePerFrame = this.vbrTimePerFrame[this.layer] / this.getFrequency();
                    if (this.version == 0 || this.version == 2) {
                        timePerFrame /= 2.0;
                    }
                    msPerFrame = (float)(timePerFrame * 1000.0);
                } else {
                    float[][] msPerFrameTable = new float[][]{{8.707483f, 8.0f, 12.0f}, {26.12245f, 24.0f, 36.0f}, {26.12245f, 24.0f, 36.0f}};
                    msPerFrame = msPerFrameTable[this.layer - 1][this.sampleFrequency];
                }
                bitrate = (int)(vbrBits / (msPerFrame * this.vbrFrames)) * 1000;
            } else {
                bitrate = BITRATES[this.version][this.layer - 1][this.bitrateIndex];
            }
            bitrateText = stringBuilder.append(Integer.toString(bitrate / 1000)).append(" kb/s").toString();
        } else {
            bitrateText = BITRATE_STRINGS[this.version][this.layer - 1][this.bitrateIndex];
        }
        buffer.append(bitrateText);
        return buffer.toString();
    }

     void readHeader(Mp3Bitstream stream, Mp3Crc16[] crcHolder) throws Mp3BitstreamException {
        int synced = 0;
        int header;
        int frameBytes;
        do {
            header = stream.syncHeader(this.syncMode);
            if (this.syncMode == Mp3Bitstream.initialSync) {
                this.version = header >>> 19 & 1;
                if ((header >>> 20 & 1) == 0) {
                    if (this.version == 0) {
                        this.version = 2;
                    } else {
                        throw stream.newBitstreamException(256);
                    }
                }
                this.sampleFrequency = header >>> 10 & 3;
                if (this.sampleFrequency == 3) {
                    throw stream.newBitstreamException(256);
                }
            }
            this.layer = 4 - (header >>> 17) & 3;
            this.protectionBit = header >>> 16 & 1;
            this.bitrateIndex = header >>> 12 & 0xF;
            this.paddingBit = header >>> 9 & 1;
            this.mode = header >>> 6 & 3;
            this.modeExtension = header >>> 4 & 3;
            this.intensityStereoBound = this.mode == 1 ? (this.modeExtension << 2) + 4 : 0;
            if ((header >>> 3 & 1) == 1) {
            }
            if ((header >>> 2 & 1) == 1) {
            }
            if (this.layer == 1) {
                this.subbandCount = 32;
            } else {
                int bitrateClass = this.bitrateIndex;
                if (this.mode != 3) {
                    bitrateClass = bitrateClass == 4 ? 1 : (bitrateClass -= 4);
                }
                this.subbandCount = bitrateClass == 1 || bitrateClass == 2 ? (this.sampleFrequency == 2 ? 12 : 8) : (this.sampleFrequency == 1 || bitrateClass >= 3 && bitrateClass <= 5 ? 27 : 30);
            }
            if (this.intensityStereoBound > this.subbandCount) {
                this.intensityStereoBound = this.subbandCount;
            }
            if (this.layer == 1) {
                this.frameSize = 12 * BITRATES[this.version][0][this.bitrateIndex] / frequencies[this.version][this.sampleFrequency];
                if (this.paddingBit != 0) {
                    ++this.frameSize;
                }
                this.frameSize <<= 2;
                this.slotCount = 0;
            } else {
                this.frameSize = 144 * BITRATES[this.version][this.layer - 1][this.bitrateIndex] / frequencies[this.version][this.sampleFrequency];
                if (this.version == 0 || this.version == 2) {
                    this.frameSize >>= 1;
                }
                if (this.paddingBit != 0) {
                    ++this.frameSize;
                }
                this.slotCount = this.layer == 3 ? (this.version == 1 ? this.frameSize - (this.mode == 3 ? 17 : 32) - (this.protectionBit != 0 ? 0 : 2) - 4 : this.frameSize - (this.mode == 3 ? 9 : 17) - (this.protectionBit != 0 ? 0 : 2) - 4) : 0;
            }
            this.frameSize -= 4;
            frameBytes = this.frameSize;
            int bytesRead = stream.readFully(stream.frameBytes, 0, frameBytes);
            stream.frameSize = frameBytes;
            stream.wordPointer = -1;
            stream.bitIndex = -1;
            int readCount = bytesRead;
            if (this.frameSize >= 0 && readCount != this.frameSize) {
                throw stream.newBitstreamException(261);
            }
            if (stream.isSyncCurrentPosition((int)this.syncMode)) {
                if (this.syncMode == Mp3Bitstream.initialSync) {
                    this.syncMode = Mp3Bitstream.strictSync;
                    frameBytes = header & 0xFFF80CC0;
                    stream.syncWord = frameBytes & 0xFFFFFF3F;
                    stream.singleChannelMode = (frameBytes & 0xC0) == 192;
                }
                synced = 1;
                continue;
            }
            stream.unreadFrame();
        } while (synced == 0);
        frameBytes = 0;
        byte[] frameData = stream.frameBytes;
        synced = stream.frameSize;
        for (int j = 0; j < synced; j += 4) {
            byte second = 0;
            byte third = 0;
            byte fourth = 0;
            byte first = frameData[j];
            if (j + 1 < synced) {
                second = frameData[j + 1];
            }
            if (j + 2 < synced) {
                third = frameData[j + 2];
            }
            if (j + 3 < synced) {
                fourth = frameData[j + 3];
            }
            stream.frameBuffer[frameBytes++] = first << 24 & 0xFF000000 | second << 16 & 0xFF0000 | third << 8 & 0xFF00 | fourth & 0xFF;
        }
        stream.wordPointer = 0;
        stream.bitIndex = 0;
        if (this.protectionBit == 0) {
            this.checksum = (short)stream.getBits(16);
            if (this.crc == null) {
                this.crc = new Mp3Crc16();
            }
            this.crc.addBits(header, 16);
            crcHolder[0] = this.crc;
        } else {
            crcHolder[0] = null;
        }
    }

    public int getVersion() {
        return this.version;
    }

    public int getFrequency() {
        return frequencies[this.version][this.sampleFrequency];
    }

    public int getModeExtension() {
        return this.modeExtension;
    }
}

