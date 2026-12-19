package com.ownProject.rigflow.editor.backend;

import com.ownProject.rigflow.editor.lib.vorbis.OggPacket;
import com.ownProject.rigflow.editor.lib.vorbis.OggPage;

public final class OggStreamState {
    public byte[] bodyData;
    private int bodyStorage;
    private int bodyFill;
    private int bodyReturned;
    public int[] lacingValues;
    public long[] granuleValues;
    private int lacingStorage;
    private int lacingFill;
    private int lacingPacket;
    private int lacingReturned;
    public int serialNo;
    private int pageNo;
    private long packetNo;

    public OggStreamState() {
        this.init();
    }

    public void init() {
        this.bodyStorage = 16384;
        this.bodyData = new byte[this.bodyStorage];
        this.lacingStorage = 1024;
        this.lacingValues = new int[this.lacingStorage];
        this.granuleValues = new long[this.lacingStorage];
    }

    public void clear() {
        this.bodyData = null;
        this.lacingValues = null;
        this.granuleValues = null;
    }

    private void bodyExpand(int needed) {
        if (this.bodyStorage <= this.bodyFill + needed) {
            this.bodyStorage += needed + 1024;
            byte[] expanded = new byte[this.bodyStorage];
            System.arraycopy(this.bodyData, 0, expanded, 0, this.bodyData.length);
            this.bodyData = expanded;
        }
    }

    private void lacingExpand(int needed) {
        if (this.lacingStorage <= this.lacingFill + needed) {
            this.lacingStorage += needed + 32;
            int[] expanded = new int[this.lacingStorage];
            System.arraycopy(this.lacingValues, 0, expanded, 0, this.lacingValues.length);
            this.lacingValues = expanded;
            long[] longArray = new long[this.lacingStorage];
            System.arraycopy(this.granuleValues, 0, longArray, 0, this.granuleValues.length);
            this.granuleValues = longArray;
        }
    }

    public int packetOut(OggPacket packet) {
        int ptr = this.lacingReturned++;
        if (this.lacingPacket <= ptr) {
            return 0;
        }
        if ((this.lacingValues[ptr] & 0x400) != 0) {
            ++this.packetNo;
            return -1;
        }
        int size = this.lacingValues[ptr] & 0xFF;
        int bytes = 0;
        packet.packetBase = this.bodyData;
        packet.packet = this.bodyReturned;
        packet.endOfStream = this.lacingValues[ptr] & 0x200;
        packet.beginOfStream = this.lacingValues[ptr] & 0x100;
        bytes += size;
        while (size == 255) {
            int lacingValue = this.lacingValues[++ptr];
            size = lacingValue & 0xFF;
            if ((lacingValue & 0x200) != 0) {
                packet.endOfStream = 512;
            }
            bytes += size;
        }
        packet.packetNo = this.packetNo++;
        packet.granulePos = this.granuleValues[ptr];
        packet.bytes = bytes;
        this.bodyReturned += bytes;
        this.lacingReturned = ptr + 1;
        return 1;
    }

    public int pageIn(OggPage page) {
        byte[] headerBase = page.headerBase;
        int headerOffset = page.header;
        byte[] bodyBase = page.bodyBase;
        int bodyOffset = page.body;
        int bodySize = page.bodyLength;
        int segmentPtr = 0;
        int version = page.version();
        int continued = page.continued();
        int bos = page.beginOfStream();
        int eos = page.endOfStream();
        long granulePos = page.granulePos();
        int pageSerialNo = page.serialNo();
        int pageNumber = page.pageNo();
        int segments = headerBase[headerOffset + 26] & 0xFF;
        int lacingIndex = this.lacingReturned;
        int segmentValue = this.bodyReturned;
        if (segmentValue != 0) {
            this.bodyFill -= segmentValue;
            if (this.bodyFill != 0) {
                System.arraycopy(this.bodyData, segmentValue, this.bodyData, 0, this.bodyFill);
            }
            this.bodyReturned = 0;
        }
        if (lacingIndex != 0) {
            if (this.lacingFill - lacingIndex != 0) {
                System.arraycopy(this.lacingValues, lacingIndex, this.lacingValues, 0, this.lacingFill - lacingIndex);
                System.arraycopy(this.granuleValues, lacingIndex, this.granuleValues, 0, this.lacingFill - lacingIndex);
            }
            this.lacingFill -= lacingIndex;
            this.lacingPacket -= lacingIndex;
            this.lacingReturned = 0;
        }
        if (pageSerialNo != this.serialNo) {
            return -1;
        }
        if (version > 0) {
            return -1;
        }
        this.lacingExpand(segments + 1);
        if (pageNumber != this.pageNo) {
            lacingIndex = this.lacingPacket;
            while (lacingIndex < this.lacingFill) {
                this.bodyFill -= this.lacingValues[lacingIndex] & 0xFF;
                ++lacingIndex;
            }
            this.lacingFill = this.lacingPacket;
            if (this.pageNo != -1) {
                this.lacingValues[this.lacingFill++] = 1024;
                ++this.lacingPacket;
            }
            if (continued != 0) {
                bos = 0;
                while (segmentPtr < segments) {
                    segmentValue = headerBase[headerOffset + 27 + segmentPtr] & 0xFF;
                    bodyOffset += segmentValue;
                    bodySize -= segmentValue;
                    if (segmentValue < 255) {
                        ++segmentPtr;
                        break;
                    }
                    ++segmentPtr;
                }
            }
        }
        if (bodySize != 0) {
            this.bodyExpand(bodySize);
            System.arraycopy(bodyBase, bodyOffset, this.bodyData, this.bodyFill, bodySize);
            this.bodyFill += bodySize;
        }
        lacingIndex = -1;
        while (segmentPtr < segments) {
            this.lacingValues[this.lacingFill] = segmentValue = headerBase[headerOffset + 27 + segmentPtr] & 0xFF;
            this.granuleValues[this.lacingFill] = -1L;
            if (bos != 0) {
                int flagIndex = this.lacingFill;
                this.lacingValues[flagIndex] = this.lacingValues[flagIndex] | 0x100;
                bos = 0;
            }
            if (segmentValue < 255) {
                lacingIndex = this.lacingFill;
            }
            ++this.lacingFill;
            ++segmentPtr;
            if (segmentValue >= 255) continue;
            this.lacingPacket = this.lacingFill;
        }
        if (lacingIndex != -1) {
            this.granuleValues[lacingIndex] = granulePos;
        }
        if (eos != 0) {
            if (this.lacingFill > 0) {
                int lastIndex = this.lacingFill - 1;
                this.lacingValues[lastIndex] = this.lacingValues[lastIndex] | 0x200;
            }
        }
        this.pageNo = pageNumber + 1;
        return 0;
    }
}

