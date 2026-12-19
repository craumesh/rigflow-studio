package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3Crc16 {
    private static short polynomial = (short)-32763;
    short crc = (short)-1;

    public void addBits(int bitString, int length) {
        int bitMask = 1 << length - 1;
        do {
            if ((this.crc & 0x8000) == 0 ^ (bitString & bitMask) == 0) {
                this.crc = (short)(this.crc << 1);
                this.crc = (short)(this.crc ^ polynomial);
                continue;
            }
            this.crc = (short)(this.crc << 1);
        } while ((bitMask >>>= 1) != 0);
    }
}

