package com.ownProject.rigflow.editor.export.encoder;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.CRC32;
import java.util.zip.CheckedOutputStream;

public final class PngChunkWriter extends DataOutputStream {
    private ByteArrayOutputStream buffer;
    private CRC32 crc;

    PngChunkWriter(int initialSize) {
        this(new ByteArrayOutputStream(initialSize), new CRC32());
    }

    private PngChunkWriter(ByteArrayOutputStream output, CRC32 checksum) {
        super(new CheckedOutputStream(output, checksum));
        this.buffer = output;
        this.crc = checksum;
    }

    public void endChunk(DataOutputStream target) throws IOException {
        this.flush();
        target.writeInt(this.buffer.size() - 4);
        this.buffer.writeTo(target);
        target.writeInt((int)this.crc.getValue());
        this.buffer.reset();
        this.crc.reset();
    }
}

