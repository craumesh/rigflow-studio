package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.io.IOException;

public class QuickTimeDataAtom extends QuickTimeAtom {
    protected QuickTimeCompositeAtomWriteFilterOutputStream dataOut;
    protected boolean isFinished;
    private QuickTimeStreamBase movieStream;

    public QuickTimeDataAtom(QuickTimeStreamBase stream, String type) throws IOException {
        super(stream, type);
        this.movieStream = stream;
        stream.imageOutputStream.writeLong(0L);
        this.dataOut = new QuickTimeCompositeAtomWriteFilterOutputStream(new QuickTimeCompositeAtomWriteOutputStream(stream.imageOutputStream));
    }

    public final QuickTimeCompositeAtomWriteFilterOutputStream getOutputStream() {
        if (this.isFinished) {
            throw new IllegalStateException("DataAtom is finished");
        }
        return this.dataOut;
    }

    @Override
    public void finish() throws IOException {
        if (!this.isFinished) {
            long sizeBefore = this.getSize();
            if (this.getSize() > 0xFFFFFFFFL) {
                throw new IOException("DataAtom \"" + this.type + "\" is too large: " + this.getSize());
            }
            long savedPosition = this.movieStream.getRelativeStreamPosition();
            this.movieStream.seekRelative(this.offset);
            QuickTimeCompositeAtomWriteFilterOutputStream headerOut = new QuickTimeCompositeAtomWriteFilterOutputStream(new QuickTimeCompositeAtomWriteOutputStream(this.movieStream.imageOutputStream));
            headerOut.writeUInt(this.getSize());
            headerOut.writeType(this.type);
            this.movieStream.seekRelative(savedPosition);
            this.isFinished = true;
            long sizeAfter = this.getSize();
            if (sizeBefore != sizeAfter) {
                EditorGlobals.logWarning("Size mismatch: " + sizeBefore + " -> " + sizeAfter);
            }
        }
    }

    @Override
    public long getSize() {
        return 8L + this.dataOut.size();
    }
}

