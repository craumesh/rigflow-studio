package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisComment;

public final class VorbisInfo {
    private int version;
    public int channels;
    public int rate;
    private int bitrateUpper;
    private int bitrateNominal;
    private int bitrateLower;
    public int[] blockSizes = new int[2];
    public int modes;
    private int maps;
    int times;
    int floors;
    int residues;
    public int books;
    int psys;
    public VorbisModeInfo[] modeParam = null;
    public int[] mapType = null;
    public Object[] mapParam = null;
    int[] timeType = null;
    Object[] timeParam = null;
    int[] floorType = null;
    Object[] floorParam = null;
    int[] residueType = null;
    Object[] residueParam = null;
    public VorbisStaticCodeBook[] bookParam = null;
    private VorbisPsyInfo[] psyParam = new VorbisPsyInfo[64];

    public void clear() {
        int i = 0;
        while (i < this.modes) {
            this.modeParam[i] = null;
            ++i;
        }
        this.modeParam = null;
        i = 0;
        while (i < this.maps) {
            VorbisMappingFunc.mappingFunctions[this.mapType[i]].freeInfo(this.mapParam[i]);
            ++i;
        }
        this.mapParam = null;
        i = 0;
        while (i < this.times) {
            VorbisTimeFunc.timeFunctions[this.timeType[i]].freeInfo(this.timeParam[i]);
            ++i;
        }
        this.timeParam = null;
        i = 0;
        while (i < this.floors) {
            VorbisFloorFunc.floorFunctions[this.floorType[i]].freeInfo(this.floorParam[i]);
            ++i;
        }
        this.floorParam = null;
        i = 0;
        while (i < this.residues) {
            VorbisResidueFunc.residueFunctions[this.residueType[i]].freeInfo(this.residueParam[i]);
            ++i;
        }
        this.residueParam = null;
        i = 0;
        Object discarded;
        while (i < this.books) {
            if (this.bookParam[i] != null) {
                discarded = this.bookParam[i];
                this.bookParam[i] = null;
            }
            ++i;
        }
        this.bookParam = null;
        i = 0;
        while (i < this.psys) {
            discarded = this.psyParam[i];
            ++i;
        }
    }

    private int unpackInfo(AudioByteUtils buffer) {
        this.version = buffer.readBits(32);
        if (this.version != 0) {
            return -1;
        }
        this.channels = buffer.readBits(8);
        this.rate = buffer.readBits(32);
        this.bitrateUpper = buffer.readBits(32);
        this.bitrateNominal = buffer.readBits(32);
        this.bitrateLower = buffer.readBits(32);
        this.blockSizes[0] = 1 << buffer.readBits(4);
        this.blockSizes[1] = 1 << buffer.readBits(4);
        if (this.rate < 1 || this.channels < 1 || this.blockSizes[0] < 8 || this.blockSizes[1] < this.blockSizes[0] || buffer.readBits(1) != 1) {
            this.clear();
            return -1;
        }
        return 0;
    }

    private int unpackBooks(AudioByteUtils buffer) {
        this.books = buffer.readBits(8) + 1;
        if (this.bookParam == null || this.bookParam.length != this.books) {
            this.bookParam = new VorbisStaticCodeBook[this.books];
        }
        int i = 0;
        while (i < this.books) {
            this.bookParam[i] = new VorbisStaticCodeBook();
            int result = unpackBook(buffer, this.bookParam[i]);
            if (result != 0) {
                this.clear();
                return -1;
            }
            ++i;
        }
        this.times = buffer.readBits(6) + 1;
        if (this.timeType == null || this.timeType.length != this.times) {
            this.timeType = new int[this.times];
        }
        if (this.timeParam == null || this.timeParam.length != this.times) {
            this.timeParam = new Object[this.times];
        }
        i = 0;
        while (i < this.times) {
            this.timeType[i] = buffer.readBits(16);
            if (this.timeType[i] < 0 || this.timeType[i] >= 1) {
                this.clear();
                return -1;
            }
            this.timeParam[i] = VorbisTimeFunc.timeFunctions[this.timeType[i]].unpack(this, buffer);
            if (this.timeParam[i] == null) {
                this.clear();
                return -1;
            }
            ++i;
        }
        this.floors = buffer.readBits(6) + 1;
        if (this.floorType == null || this.floorType.length != this.floors) {
            this.floorType = new int[this.floors];
        }
        if (this.floorParam == null || this.floorParam.length != this.floors) {
            this.floorParam = new Object[this.floors];
        }
        i = 0;
        while (i < this.floors) {
            this.floorType[i] = buffer.readBits(16);
            if (this.floorType[i] < 0 || this.floorType[i] >= 2) {
                this.clear();
                return -1;
            }
            this.floorParam[i] = VorbisFloorFunc.floorFunctions[this.floorType[i]].unpack(this, buffer);
            if (this.floorParam[i] == null) {
                this.clear();
                return -1;
            }
            ++i;
        }
        this.residues = buffer.readBits(6) + 1;
        if (this.residueType == null || this.residueType.length != this.residues) {
            this.residueType = new int[this.residues];
        }
        if (this.residueParam == null || this.residueParam.length != this.residues) {
            this.residueParam = new Object[this.residues];
        }
        i = 0;
        while (i < this.residues) {
            this.residueType[i] = buffer.readBits(16);
            if (this.residueType[i] < 0 || this.residueType[i] >= 3) {
                this.clear();
                return -1;
            }
            this.residueParam[i] = VorbisResidueFunc.residueFunctions[this.residueType[i]].unpack(this, buffer);
            if (this.residueParam[i] == null) {
                this.clear();
                return -1;
            }
            ++i;
        }
        this.maps = buffer.readBits(6) + 1;
        if (this.mapType == null || this.mapType.length != this.maps) {
            this.mapType = new int[this.maps];
        }
        if (this.mapParam == null || this.mapParam.length != this.maps) {
            this.mapParam = new Object[this.maps];
        }
        i = 0;
        while (i < this.maps) {
            this.mapType[i] = buffer.readBits(16);
            if (this.mapType[i] < 0 || this.mapType[i] >= 1) {
                this.clear();
                return -1;
            }
            this.mapParam[i] = VorbisMappingFunc.mappingFunctions[this.mapType[i]].unpack(this, buffer);
            if (this.mapParam[i] == null) {
                this.clear();
                return -1;
            }
            ++i;
        }
        this.modes = buffer.readBits(6) + 1;
        if (this.modeParam == null || this.modeParam.length != this.modes) {
            this.modeParam = new VorbisModeInfo[this.modes];
        }
        i = 0;
        while (i < this.modes) {
            this.modeParam[i] = new VorbisModeInfo();
            this.modeParam[i].blockFlag = buffer.readBits(1);
            this.modeParam[i].windowType = buffer.readBits(16);
            this.modeParam[i].transformType = buffer.readBits(16);
            this.modeParam[i].mapping = buffer.readBits(8);
            if (this.modeParam[i].windowType >= 1 || this.modeParam[i].transformType >= 1 || this.modeParam[i].mapping >= this.maps) {
                this.clear();
                return -1;
            }
            ++i;
        }
        if (buffer.readBits(1) != 1) {
            this.clear();
            return -1;
        }
        return 0;
    }

    private static int unpackBook(AudioByteUtils bookBuffer, VorbisStaticCodeBook codeBook) {
        if (bookBuffer.readBits(24) != 5653314) {
            return -1;
        }
        codeBook.dim = bookBuffer.readBits(16);
        codeBook.entries = bookBuffer.readBits(24);
        if (codeBook.entries == -1) {
            return -1;
        }
        int entry;
        int codeLength;
        switch (bookBuffer.readBits(1)) {
            case 0:
                codeBook.lengthList = new int[codeBook.entries];
                if (bookBuffer.readBits(1) != 0) {
                    entry = 0;
                    while (entry < codeBook.entries) {
                        if (bookBuffer.readBits(1) != 0) {
                            codeLength = bookBuffer.readBits(5);
                            if (codeLength == -1) {
                                return -1;
                            }
                            codeBook.lengthList[entry] = codeLength + 1;
                        } else {
                            codeBook.lengthList[entry] = 0;
                        }
                        ++entry;
                    }
                    break;
                }
                entry = 0;
                while (entry < codeBook.entries) {
                    codeLength = bookBuffer.readBits(5);
                    if (codeLength == -1) {
                        return -1;
                    }
                    codeBook.lengthList[entry] = codeLength + 1;
                    ++entry;
                }
                break;
            case 1:
                codeLength = bookBuffer.readBits(5) + 1;
                codeBook.lengthList = new int[codeBook.entries];
                entry = 0;
                while (entry < codeBook.entries) {
                    int num = codeBook.entries - entry;
                    int bits = 0;
                    while (num != 0) {
                        ++bits;
                        num >>>= 1;
                    }
                    num = bookBuffer.readBits(bits);
                    if (num == -1) {
                        return -1;
                    }
                    bits = 0;
                    while (bits < num) {
                        codeBook.lengthList[entry] = codeLength;
                        ++bits;
                        ++entry;
                    }
                    ++codeLength;
                }
                break;
            default:
                return -1;
        }
        codeBook.mapType = bookBuffer.readBits(4);
        switch (codeBook.mapType) {
            case 0:
                break;
            case 1: 
            case 2:
                codeBook.qMin = bookBuffer.readBits(32);
                codeBook.qDelta = bookBuffer.readBits(32);
                codeBook.qQuant = bookBuffer.readBits(4) + 1;
                codeBook.qSequenceP = bookBuffer.readBits(1);
                codeLength = 0;
                switch (codeBook.mapType) {
                    case 1:
                        codeLength = codeBook.maptype1QuantVals();
                        break;
                    case 2:
                        codeLength = codeBook.entries * codeBook.dim;
                }
                codeBook.quantList = new int[codeLength];
                entry = 0;
                while (entry < codeLength) {
                    codeBook.quantList[entry] = bookBuffer.readBits(codeBook.qQuant);
                    ++entry;
                }
                if (codeBook.quantList[codeLength - 1] != -1) break;
                return -1;
            default:
                return -1;
        }
        return 0;
    }

    public int synthesisHeaderIn(VorbisComment comment, OggPacket packet) {
        AudioByteUtils buffer = new AudioByteUtils();
        if (packet != null) {
            buffer.readInit(packet.packetBase, packet.packet, packet.bytes);
            byte[] signature = new byte[6];
            int packetType = buffer.readBits(8);
            buffer.readBytes(signature, 6);
            if (signature[0] != 118 || signature[1] != 111 || signature[2] != 114 || signature[3] != 98 || signature[4] != 105 || signature[5] != 115) {
                return -1;
            }
            switch (packetType) {
                case 1:
                    if (packet.beginOfStream == 0) {
                        return -1;
                    }
                    if (this.rate != 0) {
                        return -1;
                    }
                    return this.unpackInfo(buffer);
                case 3:
                    if (this.rate == 0) {
                        return -1;
                    }
                    return comment.unpack(buffer);
                case 5:
                    if (this.rate == 0 || comment.vendor == null) {
                        return -1;
                    }
                    return this.unpackBooks(buffer);
            }
        }
        return -1;
    }

    public String toString() {
        return "version:" + Integer.valueOf(this.version) + ", channels:" + Integer.valueOf(this.channels) + ", rate:" + Integer.valueOf(this.rate) + ", bitrate:" + Integer.valueOf(this.bitrateUpper) + "," + Integer.valueOf(this.bitrateNominal) + "," + Integer.valueOf(this.bitrateLower);
    }

    static final class VorbisPsyInfo {
    }
}
