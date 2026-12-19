package com.ownProject.rigflow.editor.format;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Clean, self-contained binary reader & writer primitives for RigFlow Binary (.rfb) v2.0 chunks.
 */
public final class RfbBuffer {
    private RfbBuffer() {
    }

    public static final class Writer {
        private final ByteArrayOutputStream out;
        private final RfbStringPool pool;

        public Writer(int initialCapacity, RfbStringPool pool) {
            this.out = new ByteArrayOutputStream(initialCapacity);
            this.pool = pool;
        }

        public void writeByte(int v) {
            this.out.write(v & 0xFF);
        }

        public void writeBoolean(boolean v) {
            this.out.write(v ? 1 : 0);
        }

        public void writeShort(int v) {
            this.out.write((v >>> 8) & 0xFF);
            this.out.write(v & 0xFF);
        }

        public void writeInt(int v) {
            this.out.write((v >>> 24) & 0xFF);
            this.out.write((v >>> 16) & 0xFF);
            this.out.write((v >>> 8) & 0xFF);
            this.out.write(v & 0xFF);
        }

        public void writeFloat(float v) {
            this.writeInt(Float.floatToIntBits(v));
        }

        public void writeVarInt(int value, boolean optimizePositive) {
            if (!optimizePositive) {
                value = (value << 1) ^ (value >> 31);
            }
            while ((value & ~0x7F) != 0) {
                this.out.write((value & 0x7F) | 0x80);
                value >>>= 7;
            }
            this.out.write(value & 0x7F);
        }

        /** Writes a string reference via the deduplicated global string pool (0 = null). */
        public void writeStringRef(String value) {
            int idx = this.pool.intern(value);
            this.writeVarInt(idx, true);
        }

        /** Writes an inline UTF-8 string (0 = null, 1 = "", len+1 = UTF-8 bytes). */
        public void writeRawString(String value) {
            if (value == null) {
                this.out.write(0);
                return;
            }
            if (value.isEmpty()) {
                this.out.write(1);
                return;
            }
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            this.writeVarInt(bytes.length + 1, true);
            this.out.write(bytes, 0, bytes.length);
        }

        public void writeBytes(byte[] bytes) {
            this.out.write(bytes, 0, bytes.length);
        }

        public byte[] toByteArray() {
            return this.out.toByteArray();
        }
    }

    public static final class Reader {
        private final byte[] data;
        private final int end;
        private int pos;
        private final RfbStringPool pool;

        public Reader(byte[] data, RfbStringPool pool) {
            this(data, 0, data.length, pool);
        }

        public Reader(byte[] data, int offset, int length, RfbStringPool pool) {
            this.data = data;
            this.pos = offset;
            this.end = offset + length;
            this.pool = pool;
        }

        public int remaining() {
            return this.end - this.pos;
        }

        private void ensureAvailable(int count) throws EOFException {
            if (count < 0 || count > this.end - this.pos) {
                throw new EOFException("Unexpected end of RFB chunk at offset " + this.pos + " (need " + count + " bytes, remaining " + (this.end - this.pos) + ")");
            }
        }

        public byte readByte() throws IOException {
            this.ensureAvailable(1);
            return this.data[this.pos++];
        }

        public int readUnsignedByte() throws IOException {
            this.ensureAvailable(1);
            return this.data[this.pos++] & 0xFF;
        }

        public boolean readBoolean() throws IOException {
            return this.readUnsignedByte() != 0;
        }

        public short readShort() throws IOException {
            this.ensureAvailable(2);
            int b1 = this.data[this.pos++] & 0xFF;
            int b2 = this.data[this.pos++] & 0xFF;
            return (short)((b1 << 8) | b2);
        }

        public int readUnsignedShort() throws IOException {
            return this.readShort() & 0xFFFF;
        }

        public int readInt() throws IOException {
            this.ensureAvailable(4);
            int b1 = this.data[this.pos++] & 0xFF;
            int b2 = this.data[this.pos++] & 0xFF;
            int b3 = this.data[this.pos++] & 0xFF;
            int b4 = this.data[this.pos++] & 0xFF;
            return (b1 << 24) | (b2 << 16) | (b3 << 8) | b4;
        }

        public float readFloat() throws IOException {
            return Float.intBitsToFloat(this.readInt());
        }

        public int readVarInt(boolean optimizePositive) throws IOException {
            int shift = 0;
            int result = 0;
            while (shift < 35) {
                int b = this.readUnsignedByte();
                result |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return optimizePositive ? result : ((result >>> 1) ^ -(result & 1));
                }
                shift += 7;
            }
            throw new IOException("Malformed varint in RFB chunk");
        }

        public String readStringRef() throws IOException {
            int idx = this.readVarInt(true);
            if (this.pool == null || idx < 0 || idx > this.pool.size()) {
                throw new IOException("Invalid RFB string pool reference: " + idx);
            }
            return this.pool.get(idx);
        }

        public String readRawString() throws IOException {
            int len = this.readVarInt(true);
            if (len < 0) {
                throw new IOException("Negative RFB string length: " + len);
            }
            if (len == 0) {
                return null;
            }
            if (len == 1) {
                return "";
            }
            int byteLen = len - 1;
            this.ensureAvailable(byteLen);
            String s = new String(this.data, this.pos, byteLen, StandardCharsets.UTF_8);
            this.pos += byteLen;
            return s;
        }

        public byte[] readBytes(int len) throws IOException {
            this.ensureAvailable(len);
            byte[] copy = new byte[len];
            System.arraycopy(this.data, this.pos, copy, 0, len);
            this.pos += len;
            return copy;
        }
    }
}
