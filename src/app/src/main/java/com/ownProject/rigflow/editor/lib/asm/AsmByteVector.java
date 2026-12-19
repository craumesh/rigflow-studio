package com.ownProject.rigflow.editor.lib.asm;

public final class AsmByteVector {
    byte[] data;
    int length;

    public AsmByteVector() {
        this.data = new byte[64];
    }

    public AsmByteVector(int initialCapacity) {
        this.data = new byte[initialCapacity];
    }

    AsmByteVector(byte[] data) {
        this.data = data;
        this.length = data.length;
    }

    public AsmByteVector appendByte(int byteValue) {
        int currentLength = this.length;
        if (currentLength + 1 > this.data.length) {
            this.enlarge(1);
        }
        this.data[currentLength++] = (byte)byteValue;
        this.length = currentLength;
        return this;
    }

     AsmByteVector put11(int firstByte, int secondByte) {
        int currentLength = this.length;
        if (currentLength + 2 > this.data.length) {
            this.enlarge(2);
        }
        byte[] currentData = this.data;
        this.data[currentLength++] = (byte)firstByte;
        currentData[currentLength++] = (byte)secondByte;
        this.length = currentLength;
        return this;
    }

    public AsmByteVector putShort(int shortValue) {
        int currentLength = this.length;
        if (currentLength + 2 > this.data.length) {
            this.enlarge(2);
        }
        byte[] currentData = this.data;
        this.data[currentLength++] = (byte)(shortValue >>> 8);
        currentData[currentLength++] = (byte)shortValue;
        this.length = currentLength;
        return this;
    }

     AsmByteVector put12(int byteValue, int shortValue) {
        int currentLength = this.length;
        if (currentLength + 3 > this.data.length) {
            this.enlarge(3);
        }
        byte[] currentData = this.data;
        this.data[currentLength++] = (byte)byteValue;
        currentData[currentLength++] = (byte)(shortValue >>> 8);
        currentData[currentLength++] = (byte)shortValue;
        this.length = currentLength;
        return this;
    }

     AsmByteVector put112(int firstByte, int secondByte, int shortValue) {
        int currentLength = this.length;
        if (currentLength + 4 > this.data.length) {
            this.enlarge(4);
        }
        byte[] currentData = this.data;
        this.data[currentLength++] = (byte)firstByte;
        currentData[currentLength++] = (byte)secondByte;
        currentData[currentLength++] = (byte)(shortValue >>> 8);
        currentData[currentLength++] = (byte)shortValue;
        this.length = currentLength;
        return this;
    }

    public AsmByteVector putInt(int intValue) {
        int currentLength = this.length;
        if (currentLength + 4 > this.data.length) {
            this.enlarge(4);
        }
        byte[] currentData = this.data;
        this.data[currentLength++] = (byte)(intValue >>> 24);
        currentData[currentLength++] = (byte)(intValue >>> 16);
        currentData[currentLength++] = (byte)(intValue >>> 8);
        currentData[currentLength++] = (byte)intValue;
        this.length = currentLength;
        return this;
    }

     AsmByteVector put122(int byteValue, int firstShort, int secondShort) {
        int currentLength = this.length;
        if (currentLength + 5 > this.data.length) {
            this.enlarge(5);
        }
        byte[] currentData = this.data;
        this.data[currentLength++] = (byte)byteValue;
        currentData[currentLength++] = (byte)(firstShort >>> 8);
        currentData[currentLength++] = (byte)firstShort;
        currentData[currentLength++] = (byte)(secondShort >>> 8);
        currentData[currentLength++] = (byte)secondShort;
        this.length = currentLength;
        return this;
    }

    public AsmByteVector putLong(long longValue) {
        int currentLength = this.length;
        if (currentLength + 8 > this.data.length) {
            this.enlarge(8);
        }
        byte[] currentData = this.data;
        int intPart = (int)(longValue >>> 32);
        currentData[currentLength++] = (byte)(intPart >>> 24);
        currentData[currentLength++] = (byte)(intPart >>> 16);
        currentData[currentLength++] = (byte)(intPart >>> 8);
        currentData[currentLength++] = (byte)intPart;
        intPart = (int)longValue;
        currentData[currentLength++] = (byte)(intPart >>> 24);
        currentData[currentLength++] = (byte)(intPart >>> 16);
        currentData[currentLength++] = (byte)(intPart >>> 8);
        currentData[currentLength++] = (byte)intPart;
        this.length = currentLength;
        return this;
    }

    public AsmByteVector putUTF8(String stringValue) {
        int charLength = stringValue.length();
        if (charLength > 65535) {
            throw new IllegalArgumentException("UTF8 string too large");
        }
        int currentLength = this.length;
        if (currentLength + 2 + charLength > this.data.length) {
            this.enlarge(charLength + 2);
        }
        byte[] currentData = this.data;
        this.data[currentLength++] = (byte)(charLength >>> 8);
        currentData[currentLength++] = (byte)charLength;
        for (int j = 0; j < charLength; ++j) {
            char charValue = stringValue.charAt(j);
            if (charValue < '\u0001' || charValue > '\u007f') {
                this.length = currentLength;
                return this.encodeUtf8(stringValue, j, 65535);
            }
            currentData[currentLength++] = (byte)charValue;
        }
        this.length = currentLength;
        return this;
    }

    AsmByteVector encodeUtf8(String stringValue, int offset, int maxByteLength) {
        int charLength = stringValue.length();
        int byteLength = offset;
        for (int i = offset; i < charLength; ++i) {
            char charValue = stringValue.charAt(i);
            if (charValue >= 1 && charValue <= 127) {
                ++byteLength;
            } else if (charValue <= 2047) {
                byteLength += 2;
            } else {
                byteLength += 3;
            }
        }
        if (byteLength > maxByteLength) {
            throw new IllegalArgumentException("UTF8 string too large");
        }
        int byteLengthOffset = this.length - offset - 2;
        if (byteLengthOffset >= 0) {
            this.data[byteLengthOffset] = (byte)(byteLength >>> 8);
            this.data[byteLengthOffset + 1] = (byte)byteLength;
        }
        if (this.length + byteLength - offset > this.data.length) {
            this.enlarge(byteLength - offset);
        }
        int currentLength = this.length;
        for (int i = offset; i < charLength; ++i) {
            char charValue = stringValue.charAt(i);
            if (charValue >= 1 && charValue <= 127) {
                this.data[currentLength++] = (byte)charValue;
            } else if (charValue <= 2047) {
                this.data[currentLength++] = (byte)(0xC0 | charValue >> 6 & 0x1F);
                this.data[currentLength++] = (byte)(0x80 | charValue & 0x3F);
            } else {
                this.data[currentLength++] = (byte)(0xE0 | charValue >> 12 & 0xF);
                this.data[currentLength++] = (byte)(0x80 | charValue >> 6 & 0x3F);
                this.data[currentLength++] = (byte)(0x80 | charValue & 0x3F);
            }
        }
        this.length = currentLength;
        return this;
    }

    public AsmByteVector putByteArray(byte[] byteArrayValue, int byteOffset, int byteLength) {
        if (this.length + byteLength > this.data.length) {
            this.enlarge(byteLength);
        }
        if (byteArrayValue != null) {
            System.arraycopy(byteArrayValue, byteOffset, this.data, this.length, byteLength);
        }
        this.length += byteLength;
        return this;
    }

    private void enlarge(int size) {
        int doubleCapacity = 2 * this.data.length;
        int minimalCapacity = this.length + size;
        byte[] newData = new byte[doubleCapacity > minimalCapacity ? doubleCapacity : minimalCapacity];
        System.arraycopy(this.data, 0, newData, 0, this.length);
        this.data = newData;
    }
}

