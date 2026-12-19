package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.util.LinkedList;

public final class AviCompositeChunk extends AviChunk {
    private String compositeType;
    private LinkedList<AviChunk> children;
    private boolean isFinished;
    private AbstractAviStream ownerStream;

    public AviCompositeChunk(AbstractAviStream abstractAviStream, String compositeType, String chunkType) throws IOException {
        super(abstractAviStream, chunkType);
        this.ownerStream = abstractAviStream;
        this.compositeType = compositeType;
        abstractAviStream.imageOutputStream.writeLong(0L);
        abstractAviStream.imageOutputStream.writeInt(0);
        this.children = new LinkedList<>();
    }

    public void add(AviChunk child) throws IOException {
        if (this.children.size() > 0) {
            this.children.getLast().finish();
        }
        this.children.add(child);
    }

    @Override
    public void finish() throws IOException {
        if (!this.isFinished) {
            if (this.size() > 0xFFFFFFFFL) {
                throw new IOException("CompositeChunk \"" + this.chunkType + "\" is too large: " + this.size());
            }
            long savedPosition = this.ownerStream.getRelativeStreamPosition();
            this.ownerStream.seekRelative(this.offset);
            this.ownerStream.imageOutputStream.writeInt(AbstractAviStream.typeToInt(this.compositeType));
            this.ownerStream.imageOutputStream.writeInt((int)(this.size() - 8L));
            this.ownerStream.imageOutputStream.writeInt(AbstractAviStream.typeToInt(this.chunkType));
            for (AviChunk child : this.children) {
                child.finish();
            }
            this.ownerStream.seekRelative(savedPosition);
            if (this.size() % 2L == 1L) {
                this.ownerStream.imageOutputStream.writeByte(0);
            }
            this.isFinished = true;
        }
    }

    @Override
    public long size() {
        long size = 12L;
        for (AviChunk child : this.children) {
            size += child.size() + child.size() % 2L;
        }
        return size;
    }
}

