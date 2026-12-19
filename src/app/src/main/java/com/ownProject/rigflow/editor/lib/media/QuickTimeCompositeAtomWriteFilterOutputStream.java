package com.ownProject.rigflow.editor.lib.media;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.GregorianCalendar;

public class QuickTimeCompositeAtomWriteFilterOutputStream extends FilterOutputStream {
    private static long macTimestampEpoch = new GregorianCalendar(1904, 0, 1).getTimeInMillis();
    private long written;

    public QuickTimeCompositeAtomWriteFilterOutputStream(OutputStream outputStream) {
        super(outputStream);
    }

    public final void writeType(String type) throws IOException {
        if (type.length() != 4) {
            throw new IllegalArgumentException("type string must have 4 characters");
        }
        this.out.write(type.getBytes(StandardCharsets.US_ASCII), 0, 4);
        this.incCount(4);
    }

    public final void writeByte(int value) throws IOException {
        this.out.write(value);
        this.incCount(1);
    }

    @Override
    public synchronized void write(byte[] buffer, int offset, int length) throws IOException {
        this.out.write(buffer, offset, length);
        this.incCount(length);
    }

    @Override
    public synchronized void write(int value) throws IOException {
        this.out.write(value);
        this.incCount(1);
    }

    public final void writeInt(int value) throws IOException {
        this.out.write(value >>> 24);
        this.out.write(value >>> 16 & 0xFF);
        this.out.write(value >>> 8 & 0xFF);
        this.out.write(value & 0xFF);
        this.incCount(4);
    }

    public final void writeUInt(long value) throws IOException {
        this.out.write((int)(value >>> 24 & 0xFFL));
        this.out.write((int)(value >>> 16 & 0xFFL));
        this.out.write((int)(value >>> 8 & 0xFFL));
        this.out.write((int)(value & 0xFFL));
        this.incCount(4);
    }

    public final void writeShort(int value) throws IOException {
        this.out.write(value >> 8 & 0xFF);
        this.out.write(value & 0xFF);
        this.incCount(2);
    }

    public final void writeBCD2(int value) throws IOException {
        this.out.write(value % 100 / 10 << 4 | value % 10);
        this.incCount(1);
    }

    public final void writeBCD4(int value) throws IOException {
        this.out.write(value % 10000 / 1000 << 4 | value % 1000 / 100);
        this.out.write(value % 100 / 10 << 4 | value % 10);
        this.incCount(2);
    }

    public final void writeMacTimestamp(Date date) throws IOException {
        long millis = date.getTime();
        long qtMillis = millis - macTimestampEpoch;
        long qtSeconds = qtMillis / 1000L;
        this.writeUInt(qtSeconds);
    }

    public final void writeFixed16D16(double x) throws IOException {
        double absValue = x >= 0.0 ? x : -x;
        int integerPart = (int)Math.floor(absValue);
        int fixedValue = (int)((absValue - integerPart) * 65536.0);
        fixedValue = (integerPart << 16) + fixedValue;
        if (x < 0.0) {
            --fixedValue;
        }
        this.writeInt(fixedValue);
    }

    public final void writeFixed2D30(double x) throws IOException {
        double absValue = x >= 0.0 ? x : -x;
        int integerPart = (int)absValue;
        int fixedValue = (int)((absValue - integerPart) * 1.073741824E9);
        fixedValue = (integerPart << 30) + fixedValue;
        if (x < 0.0) {
            --fixedValue;
        }
        this.writeInt(fixedValue);
    }

    public final void writeFixed8D8(float value) throws IOException {
        float absValue = value >= 0.0f ? value : -value;
        int integerPart = (int)absValue;
        int fixedValue = (int)((absValue - integerPart) * 256.0f);
        fixedValue = (integerPart << 8) + fixedValue;
        if (value < 0.0f) {
            --fixedValue;
        }
        this.writeUShort(fixedValue);
    }

    public final void writePString(String text) throws IOException {
        if (text.length() > 65535) {
            throw new IllegalArgumentException("String too long for PString");
        }
        if (text.length() != 0 && text.length() < 256) {
            this.out.write(text.length());
        } else {
            this.out.write(0);
            this.writeShort(text.length());
        }
        for (int j = 0; j < text.length(); ++j) {
            this.out.write(text.charAt(j));
        }
        this.incCount(1 + text.length());
    }

    public final void writeFixedPString(String text, int fieldLength) throws IOException {
        if (text.length() > fieldLength) {
            throw new IllegalArgumentException("String too long for PString of length " + fieldLength);
        }
        if (text.length() != 0 && text.length() < 256) {
            this.out.write(text.length());
        } else {
            this.out.write(0);
            this.writeShort(text.length());
        }
        int index;
        for (index = 0; index < text.length(); ++index) {
            this.out.write(text.charAt(index));
        }
        for (index = 1 + text.length(); index < fieldLength; ++index) {
            this.out.write(0);
        }
        this.incCount(fieldLength);
    }

    public final void writeLong(long value) throws IOException {
        this.out.write((int)(value >>> 56) & 0xFF);
        this.out.write((int)(value >>> 48) & 0xFF);
        this.out.write((int)(value >>> 40) & 0xFF);
        this.out.write((int)(value >>> 32) & 0xFF);
        this.out.write((int)(value >>> 24) & 0xFF);
        this.out.write((int)(value >>> 16) & 0xFF);
        this.out.write((int)(value >>> 8) & 0xFF);
        this.out.write((int)value & 0xFF);
        this.incCount(8);
    }

    public final void writeUShort(int value) throws IOException {
        this.out.write(value >> 8 & 0xFF);
        this.out.write(value & 0xFF);
        this.incCount(2);
    }

    private void incCount(int delta) {
        long newCount = this.written + delta;
        if (newCount < 0L) {
            newCount = Long.MAX_VALUE;
        }
        this.written = newCount;
    }

    public final long size() {
        return this.written;
    }
}

