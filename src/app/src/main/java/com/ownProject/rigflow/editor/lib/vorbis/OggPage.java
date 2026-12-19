package com.ownProject.rigflow.editor.lib.vorbis;

public final class OggPage {
    static int[] crcLookup;
    public byte[] headerBase;
    public int header;
    public int headerLength;
    public byte[] bodyBase;
    public int body;
    public int bodyLength;

    public int version() {
        return this.headerBase[this.header + 4] & 0xFF;
    }

    public int continued() {
        return this.headerBase[this.header + 5] & 1;
    }

    public int beginOfStream() {
        return this.headerBase[this.header + 5] & 2;
    }

    public int endOfStream() {
        return this.headerBase[this.header + 5] & 4;
    }

    public long granulePos() {
        long pos = this.headerBase[this.header + 13] & 0xFF;
        pos = pos << 8 | (long)(this.headerBase[this.header + 12] & 0xFF);
        pos = pos << 8 | (long)(this.headerBase[this.header + 11] & 0xFF);
        pos = pos << 8 | (long)(this.headerBase[this.header + 10] & 0xFF);
        pos = pos << 8 | (long)(this.headerBase[this.header + 9] & 0xFF);
        pos = pos << 8 | (long)(this.headerBase[this.header + 8] & 0xFF);
        pos = pos << 8 | (long)(this.headerBase[this.header + 7] & 0xFF);
        pos = pos << 8 | (long)(this.headerBase[this.header + 6] & 0xFF);
        return pos;
    }

    public int serialNo() {
        return this.headerBase[this.header + 14] & 0xFF | (this.headerBase[this.header + 15] & 0xFF) << 8 | (this.headerBase[this.header + 16] & 0xFF) << 16 | (this.headerBase[this.header + 17] & 0xFF) << 24;
    }

    public int pageNo() {
        return this.headerBase[this.header + 18] & 0xFF | (this.headerBase[this.header + 19] & 0xFF) << 8 | (this.headerBase[this.header + 20] & 0xFF) << 16 | (this.headerBase[this.header + 21] & 0xFF) << 24;
    }

    static {
        crcLookup = new int[256];
        int index = 0;
        while (index < crcLookup.length) {
            int entry = index;
            int crc = entry;
            crc = entry << 24;
            int bit = 0;
            while (bit < 8) {
                crc = (crc & Integer.MIN_VALUE) != 0 ? crc << 1 ^ 0x4C11DB7 : (crc <<= 1);
                ++bit;
            }
            OggPage.crcLookup[entry] = crc;
            ++index;
        }
    }
}

