package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.nio.ByteOrder;
import javax.imageio.stream.ImageOutputStream;

public final class AviDataChunk extends AviChunk {
    private ImageOutputStream data;
    private boolean isFinished;
    private long finishedSize;
    private AbstractAviStream ownerStream;

    public AviDataChunk(AbstractAviStream abstractAviStream, String chunkType) throws IOException {
        this(abstractAviStream, chunkType, -1L);
    }

    public AviDataChunk(AbstractAviStream abstractAviStream, String chunkType, long dataSize) throws IOException {
        super(abstractAviStream, chunkType);
        this.ownerStream = abstractAviStream;
        this.data = new AviChunkOutputStream(abstractAviStream.imageOutputStream, ByteOrder.LITTLE_ENDIAN, false);
        this.data.writeInt(AbstractAviStream.typeToInt(this.chunkType));
        this.data.writeInt((int)Math.max(0L, dataSize));
        this.finishedSize = dataSize == -1L ? -1L : dataSize + 8L;
    }

    public ImageOutputStream getOutputStream() {
        if (this.isFinished) {
            throw new IllegalStateException("DataChunk is finished");
        }
        return this.data;
    }

    @Override
    public void finish() throws IOException {
        if (!this.isFinished) {
            if (this.finishedSize == -1L) {
                this.finishedSize = this.size();
                if (this.finishedSize > 0xFFFFFFFFL) {
                    throw new IOException("DataChunk \"" + this.chunkType + "\" is too large: " + this.size());
                }
                this.ownerStream.seekRelative(this.offset + 4L);
                this.ownerStream.imageOutputStream.writeInt((int)(this.finishedSize - 8L));
                this.ownerStream.seekRelative(this.offset + this.finishedSize);
            } else if (this.size() != this.finishedSize) {
                throw new IOException("DataChunk \"" + this.chunkType + "\" actual size differs from given size: actual size:" + this.size() + " given size:" + this.finishedSize);
            }
            if (this.size() % 2L == 1L) {
                this.ownerStream.imageOutputStream.writeByte(0);
            }
            this.isFinished = true;
        }
    }

    @Override
    public long size() {
        if (this.isFinished) {
            return this.finishedSize;
        }
        try {
            return this.data.length();
        }
        catch (IOException e) {
            InternalError error = new InternalError("IOException");
            error.initCause(e);
            throw error;
        }
    }
}

