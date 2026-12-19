package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;

public final class QuickTimeCompositeAtom extends QuickTimeAtom {
    private QuickTimeCompositeAtomWriteFilterOutputStream dataOut;
    private boolean isFinished;
    private QuickTimeStreamBase movieStream;

    public QuickTimeCompositeAtom(QuickTimeStreamBase stream, String type) throws IOException {
        super(stream, type);
        this.movieStream = stream;
        stream.imageOutputStream.writeLong(0L);
        stream.imageOutputStream.writeLong(0L);
        this.dataOut = new QuickTimeCompositeAtomWriteFilterOutputStream(new QuickTimeCompositeAtomWriteOutputStream(stream.imageOutputStream)) {
            @Override
            public void flush() throws IOException {
            }
        };
    }

    public QuickTimeCompositeAtomWriteFilterOutputStream getOutputStream() {
        if (this.isFinished) {
            throw new IllegalStateException("Atom is finished");
        }
        return this.dataOut;
    }

    @Override
    public void finish() throws IOException {
        if (!this.isFinished) {
            long savedPosition = this.movieStream.getRelativeStreamPosition();
            this.movieStream.seekRelative(this.offset);
            QuickTimeCompositeAtomWriteFilterOutputStream headerOut = new QuickTimeCompositeAtomWriteFilterOutputStream(new QuickTimeCompositeAtomWriteOutputStream(this.movieStream.imageOutputStream));
            long atomSize = this.getSize();
            if (atomSize <= 0xFFFFFFFFL) {
                headerOut.writeUInt(8L);
                headerOut.writeType("wide");
                headerOut.writeUInt(atomSize - 8L);
                headerOut.writeType(this.type);
            } else {
                headerOut.writeInt(1);
                headerOut.writeType(this.type);
                headerOut.writeLong(atomSize - 8L);
            }
            this.movieStream.seekRelative(savedPosition);
            this.isFinished = true;
        }
    }

    @Override
    public long getSize() {
        return 16L + this.dataOut.size();
    }
}

