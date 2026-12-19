package com.ownProject.rigflow.editor.lib.vorbis;

public final class OggSyncState {
    public byte[] data;
    private int storage;
    private int fill;
    private int returned;
    private int unsynced;
    private int headerBytes;
    private int bodyBytes;
    private OggPage seekPage = new OggPage();
    private byte[] checksum = new byte[4];

    public int buffer(int size) {
        if (this.returned != 0) {
            this.fill -= this.returned;
            if (this.fill > 0) {
                System.arraycopy(this.data, this.returned, this.data, 0, this.fill);
            }
            this.returned = 0;
        }
        if (size > this.storage - this.fill) {
            size = size + this.fill + 4096;
            if (this.data != null) {
                byte[] byArray = new byte[size];
                System.arraycopy(this.data, 0, byArray, 0, this.data.length);
                this.data = byArray;
            } else {
                this.data = new byte[size];
            }
            this.storage = size;
        }
        return this.fill;
    }

    public int wrote(int bytes) {
        if (this.fill + bytes > this.storage) {
            return -1;
        }
        this.fill += bytes;
        return 0;
    }

    private int pageSeek(OggPage page) {
        int pageStart = this.returned;
        int bytes = this.fill - this.returned;
        if (this.headerBytes == 0) {
            if (bytes < 27) {
                return 0;
            }
            if (this.data[pageStart] != 79 || this.data[pageStart + 1] != 103 || this.data[pageStart + 2] != 103 || this.data[pageStart + 3] != 83) {
                this.headerBytes = 0;
                this.bodyBytes = 0;
                int syncPos = 0;
                int offset = 0;
                while (offset < bytes - 1) {
                    if (this.data[pageStart + 1 + offset] == 79) {
                        syncPos = pageStart + 1 + offset;
                        break;
                    }
                    ++offset;
                }
                if (syncPos == 0) {
                    syncPos = this.fill;
                }
                this.returned = syncPos;
                return -(syncPos - pageStart);
            }
            int headerSize = (this.data[pageStart + 26] & 0xFF) + 27;
            if (bytes < headerSize) {
                return 0;
            }
            int segment = 0;
            while (segment < (this.data[pageStart + 26] & 0xFF)) {
                this.bodyBytes += this.data[pageStart + 27 + segment] & 0xFF;
                ++segment;
            }
            this.headerBytes = headerSize;
        }
        if (this.bodyBytes + this.headerBytes > bytes) {
            return 0;
        }
        synchronized (this.checksum) {
            System.arraycopy(this.data, pageStart + 22, this.checksum, 0, 4);
            this.data[pageStart + 22] = 0;
            this.data[pageStart + 23] = 0;
            this.data[pageStart + 24] = 0;
            this.data[pageStart + 25] = 0;
            OggPage checkPage = this.seekPage;
            this.seekPage.headerBase = this.data;
            checkPage.header = pageStart;
            checkPage.headerLength = this.headerBytes;
            checkPage.bodyBase = this.data;
            checkPage.body = pageStart + this.headerBytes;
            checkPage.bodyLength = this.bodyBytes;
            int crc = 0;
            int byteIndex = 0;
            while (byteIndex < checkPage.headerLength) {
                crc = crc << 8 ^ OggPage.crcLookup[crc >>> 24 ^ checkPage.headerBase[checkPage.header + byteIndex] & 0xFF];
                ++byteIndex;
            }
            byteIndex = 0;
            while (byteIndex < checkPage.bodyLength) {
                crc = crc << 8 ^ OggPage.crcLookup[crc >>> 24 ^ checkPage.bodyBase[checkPage.body + byteIndex] & 0xFF];
                ++byteIndex;
            }
            checkPage.headerBase[checkPage.header + 22] = (byte)crc;
            checkPage.headerBase[checkPage.header + 23] = (byte)(crc >>> 8);
            checkPage.headerBase[checkPage.header + 24] = (byte)(crc >>> 16);
            checkPage.headerBase[checkPage.header + 25] = (byte)(crc >>> 24);
            if (this.checksum[0] != this.data[pageStart + 22] || this.checksum[1] != this.data[pageStart + 23] || this.checksum[2] != this.data[pageStart + 24] || this.checksum[3] != this.data[pageStart + 25]) {
                System.arraycopy(this.checksum, 0, this.data, pageStart + 22, 4);
                this.headerBytes = 0;
                this.bodyBytes = 0;
                int resyncPos = 0;
                int resyncOffset = 0;
                while (resyncOffset < bytes - 1) {
                if (this.data[pageStart + 1 + resyncOffset] == 79) {
                    resyncPos = pageStart + 1 + resyncOffset;
                    break;
                }
                ++resyncOffset;
            }
                if (resyncPos == 0) {
                resyncPos = this.fill;
            }
                this.returned = resyncPos;
                resyncPos = -(resyncPos - pageStart);
                return resyncPos;
            }
            pageStart = this.returned;
            if (page != null) {
                page.headerBase = this.data;
                page.header = pageStart;
                page.headerLength = this.headerBytes;
                page.bodyBase = this.data;
                page.body = pageStart + this.headerBytes;
                page.bodyLength = this.bodyBytes;
            }
            this.unsynced = 0;
            bytes = this.headerBytes + this.bodyBytes;
            this.returned += bytes;
            this.headerBytes = 0;
            this.bodyBytes = 0;
            return bytes;
        }
    }

    public int pageOut(OggPage page) {
        do {
            int result = this.pageSeek(page);
            if (result > 0) {
                return 1;
            }
            if (result != 0) continue;
            return 0;
        } while (this.unsynced != 0);
        this.unsynced = 1;
        return -1;
    }
}

