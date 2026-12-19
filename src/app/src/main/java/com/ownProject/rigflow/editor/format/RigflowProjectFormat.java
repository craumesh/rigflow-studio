package com.ownProject.rigflow.editor.format;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * RigFlow Project Container Format (RFPJ v2.0) header, framing, DEFLATE, and CRC32 integrity utilities.
 *
 * File Header (20 bytes, Big-Endian):
 *   [0..3]   Magic "RFPJ" (0x5246504A)
 *   [4..5]   Schema Major Version (uint16 = 2)
 *   [6..7]   Schema Minor Version (uint16 = 0)
 *   [8..9]   Flags (uint16: bit0=DEFLATE, bit1=CRC32)
 *   [10..11] Skeleton Count (uint16)
 *   [12..15] Payload CRC32 (uint32 over stored payload bytes)
 *   [16..19] Stored Payload Length (uint32)
 */
public final class RigflowProjectFormat {
    public static final int MAGIC = 0x5246504A; // "RFPJ"
    public static final int SCHEMA_MAJOR = 2;
    public static final int SCHEMA_MINOR = 0;
    public static final int SCHEMA_VERSION_CODE = 200;
    public static final String SCHEMA_VERSION_STRING = "2.0.0";

    public static final int FLAG_DEFLATE = 1 << 0;
    public static final int FLAG_CRC32 = 1 << 1;

    private RigflowProjectFormat() {
    }

    public static final class UnwrappedProject {
        public final int schemaMajor;
        public final int schemaMinor;
        public final int skeletonCount;
        public final byte[] rawPayload;

        public UnwrappedProject(int schemaMajor, int schemaMinor, int skeletonCount, byte[] rawPayload) {
            this.schemaMajor = schemaMajor;
            this.schemaMinor = schemaMinor;
            this.skeletonCount = skeletonCount;
            this.rawPayload = rawPayload;
        }
    }

    public static byte[] wrapPayload(byte[] rawPayload, int skeletonCount) throws IOException {
        ByteArrayOutputStream deflatedOut = new ByteArrayOutputStream(Math.max(256, rawPayload.length / 2));
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        DeflaterOutputStream dos = new DeflaterOutputStream(deflatedOut, deflater, 2048);
        try {
            dos.write(rawPayload);
            dos.finish();
        } finally {
            dos.close();
            deflater.end();
        }
        byte[] stored = deflatedOut.toByteArray();

        CRC32 crc = new CRC32();
        crc.update(stored);
        int checksum = (int)crc.getValue();

        ByteArrayOutputStream container = new ByteArrayOutputStream(20 + stored.length);
        DataOutputStream out = new DataOutputStream(container);
        out.writeInt(MAGIC);
        out.writeShort(SCHEMA_MAJOR);
        out.writeShort(SCHEMA_MINOR);
        out.writeShort(FLAG_DEFLATE | FLAG_CRC32);
        out.writeShort(skeletonCount & 0xFFFF);
        out.writeInt(checksum);
        out.writeInt(stored.length);
        out.write(stored);
        out.flush();
        return container.toByteArray();
    }

    public static UnwrappedProject unwrapPayload(byte[] fileBytes) throws IOException {
        if (fileBytes.length < 20) {
            throw new IOException("Project file too short (" + fileBytes.length + " bytes).");
        }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(fileBytes));
        int magic = in.readInt();
        if (magic != MAGIC) {
            throw new IOException("Invalid RigFlow project header (expected RFPJ, got 0x" + Integer.toHexString(magic) + ").");
        }
        int major = in.readUnsignedShort();
        int minor = in.readUnsignedShort();
        if (major > SCHEMA_MAJOR) {
            throw new IOException("Unsupported RigFlow project schema version: " + major + "." + minor);
        }
        int flags = in.readUnsignedShort();
        int skeletonCount = in.readUnsignedShort();
        int expectedCrc = in.readInt();
        int storedLen = in.readInt();
        if (storedLen < 0 || 20 + storedLen > fileBytes.length) {
            throw new IOException("Truncated RigFlow project payload (expected " + storedLen + " bytes).");
        }
        byte[] stored = new byte[storedLen];
        System.arraycopy(fileBytes, 20, stored, 0, storedLen);

        if ((flags & FLAG_CRC32) != 0) {
            CRC32 crc = new CRC32();
            crc.update(stored);
            int actualCrc = (int)crc.getValue();
            if (actualCrc != expectedCrc) {
                throw new IOException("RigFlow project CRC32 checksum mismatch (expected 0x"
                    + Integer.toHexString(expectedCrc) + ", got 0x" + Integer.toHexString(actualCrc) + ").");
            }
        }

        byte[] raw;
        if ((flags & FLAG_DEFLATE) != 0) {
            Inflater inflater = new Inflater(true);
            InflaterInputStream iis = new InflaterInputStream(new ByteArrayInputStream(stored), inflater, 2048);
            ByteArrayOutputStream rawOut = new ByteArrayOutputStream(Math.max(512, storedLen * 2));
            byte[] buf = new byte[4096];
            try {
                int bytesRead;
                while ((bytesRead = iis.read(buf)) != -1) {
                    rawOut.write(buf, 0, bytesRead);
                }
            } finally {
                iis.close();
                inflater.end();
            }
            raw = rawOut.toByteArray();
        } else {
            raw = stored;
        }
        return new UnwrappedProject(major, minor, skeletonCount, raw);
    }
}
