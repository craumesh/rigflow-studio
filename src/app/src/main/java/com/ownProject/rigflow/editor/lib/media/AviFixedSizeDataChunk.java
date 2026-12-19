package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.nio.ByteOrder;
import javax.imageio.stream.ImageOutputStream;

public final class AviFixedSizeDataChunk extends AviChunk {
    private AviChunkOutputStream data;
    private boolean isFinished;
    private long fixedSize;
    private AbstractAviStream ownerStream;

    public AviFixedSizeDataChunk(AbstractAviStream abstractAviStream, String chunkType, long dataSize) throws IOException {
        super(abstractAviStream, chunkType);
        this.ownerStream = abstractAviStream;
        this.fixedSize = dataSize;
        this.data = new AviChunkOutputStream(abstractAviStream.imageOutputStream, ByteOrder.LITTLE_ENDIAN, false);
        this.data.writeInt(AbstractAviStream.typeToInt(chunkType));
        this.data.writeInt((int)dataSize);
        byte[] zeroBytes = new byte[(int)Math.min(512L, dataSize)];
        for (long j = 0L; j < dataSize; j += Math.min(zeroBytes.length, dataSize - j)) {
            this.data.write(zeroBytes, 0, (int)Math.min(zeroBytes.length, dataSize - j));
        }
        if (dataSize % 2L == 1L) {
            abstractAviStream.imageOutputStream.writeByte(0);
        }
        this.seekToStartOfData();
    }

    public ImageOutputStream getOutputStream() {
        return this.data;
    }

    public void seekToStartOfData() throws IOException {
        this.ownerStream.seekRelative(this.offset + 8L);
    }

    public void seekToEndOfChunk() throws IOException {
        this.ownerStream.seekRelative(this.offset + 8L + this.fixedSize + this.fixedSize % 2L);
    }

    @Override
    public void finish() throws IOException {
        if (!this.isFinished) {
            this.isFinished = true;
        }
    }

    @Override
    public long size() {
        return 8L + this.fixedSize;
    }
}

