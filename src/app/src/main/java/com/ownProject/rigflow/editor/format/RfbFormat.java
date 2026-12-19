package com.ownProject.rigflow.editor.format;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * RigFlow Binary Skeleton Format (.rfb) v2.0 specification & container utilities.
 *
 * File layout (Big-Endian):
 *   Header (20 bytes):
 *     [0..3]   Magic "RFRB" (0x52465242)
 *     [4..5]   Major version (uint16 = 2)
 *     [6..7]   Minor version (uint16 = 0)
 *     [8..9]   Container flags (uint16: bit0=nonessential, bit1=compressed)
 *     [10..11] Chunk count (uint16)
 *     [12..15] Payload CRC32 (uint32 over chunk directory + stored chunk payloads)
 *     [16..19] Total uncompressed chunk payload bytes (uint32)
 *
 *   Chunk Directory (16 bytes * chunkCount):
 *     [0..3]   FourCC chunk tag (META, STRS, BONE, SLOT, IKCN, TRCN, PTCN, SKIN, EVNT, ANIM)
 *     [4..7]   Uncompressed byte length (uint32)
 *     [8..11]  Stored byte length (uint32)
 *     [12..15] Chunk flags (uint32: bit0=DEFLATE compressed)
 *
 *   Chunk Payloads (concatenated in directory order, each storedLength bytes).
 */
public final class RfbFormat {
    public static final String EXTENSION = ".rfb";
    public static final String FORMAT_VERSION_STRING = "1.0.0";

    public static final int MAGIC = 0x52465242; // "RFRB"
    public static final int VERSION_MAJOR = 2;
    public static final int VERSION_MINOR = 0;

    // Container flags
    public static final int FLAG_NONESSENTIAL = 1 << 0;
    public static final int FLAG_COMPRESSED = 1 << 1;

    // Per-chunk flags
    public static final int CHUNK_FLAG_DEFLATE = 1 << 0;

    // FourCC chunk tags
    public static final int TAG_META = fourCC('M', 'E', 'T', 'A');
    public static final int TAG_STRS = fourCC('S', 'T', 'R', 'S');
    public static final int TAG_BONE = fourCC('B', 'O', 'N', 'E');
    public static final int TAG_SLOT = fourCC('S', 'L', 'O', 'T');
    public static final int TAG_IKCN = fourCC('I', 'K', 'C', 'N');
    public static final int TAG_TRCN = fourCC('T', 'R', 'C', 'N');
    public static final int TAG_PTCN = fourCC('P', 'T', 'C', 'N');
    public static final int TAG_SKIN = fourCC('S', 'K', 'I', 'N');
    public static final int TAG_EVNT = fourCC('E', 'V', 'N', 'T');
    public static final int TAG_ANIM = fourCC('A', 'N', 'I', 'M');

    private RfbFormat() {
    }

    public static int fourCC(char a, char b, char c, char d) {
        return ((a & 0xFF) << 24) | ((b & 0xFF) << 16) | ((c & 0xFF) << 8) | (d & 0xFF);
    }

    public static boolean isRfbMagic(byte[] header) {
        return header != null && header.length >= 4
            && header[0] == 'R' && header[1] == 'F' && header[2] == 'R' && header[3] == 'B';
    }

    public static int crc32(byte[] data, int offset, int length) {
        CRC32 crc = new CRC32();
        crc.update(data, offset, length);
        return (int)crc.getValue();
    }

    public static byte[] deflate(byte[] input) {
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, false);
        try {
            deflater.setInput(input);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, input.length / 2));
            byte[] buf = new byte[4096];
            while (!deflater.finished()) {
                int count = deflater.deflate(buf);
                if (count > 0) {
                    out.write(buf, 0, count);
                }
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    public static byte[] inflate(byte[] compressed, int expectedSize) throws IOException {
        Inflater inflater = new Inflater(false);
        try {
            inflater.setInput(compressed);
            int initialCapacity = expectedSize >= 0 ? Math.min(65536, Math.max(64, expectedSize)) : 64;
            ByteArrayOutputStream out = new ByteArrayOutputStream(initialCapacity);
            byte[] buf = new byte[4096];
            long total = 0;
            while (!inflater.finished()) {
                int count = inflater.inflate(buf);
                if (count > 0) {
                    total += count;
                    if (expectedSize >= 0 && total > expectedSize) {
                        throw new IOException("Corrupt RFB chunk: inflated payload exceeds expected " + expectedSize + " bytes");
                    }
                    out.write(buf, 0, count);
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break;
                }
            }
            byte[] result = out.toByteArray();
            if (expectedSize >= 0 && result.length != expectedSize) {
                throw new IOException("Corrupt RFB chunk: expected " + expectedSize + " bytes after inflate, got " + result.length);
            }
            return result;
        } catch (DataFormatException ex) {
            throw new IOException("Corrupt DEFLATE stream in RFB chunk", ex);
        } finally {
            inflater.end();
        }
    }
}
