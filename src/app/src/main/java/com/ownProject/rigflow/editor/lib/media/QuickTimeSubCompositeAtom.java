package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.util.LinkedList;

public final class QuickTimeSubCompositeAtom extends QuickTimeDataAtom {
    private LinkedList<QuickTimeAtom> children;
    private QuickTimeStreamBase compositeStream;

    public QuickTimeSubCompositeAtom(QuickTimeStreamBase stream, String type) throws IOException {
        super(stream, type);
        this.compositeStream = stream;
        this.children = new LinkedList<>();
    }

    public void add(QuickTimeAtom child) throws IOException {
        if (this.children.size() > 0) {
            this.children.getLast().finish();
        }
        this.children.add(child);
    }

    @Override
    public void finish() throws IOException {
        if (!this.isFinished) {
            if (this.getSize() > 0xFFFFFFFFL) {
                throw new IOException("CompositeAtom \"" + this.type + "\" is too large: " + this.getSize());
            }
            long savedPosition = this.compositeStream.getRelativeStreamPosition();
            this.compositeStream.seekRelative(this.offset);
            QuickTimeCompositeAtomWriteFilterOutputStream headerOut = new QuickTimeCompositeAtomWriteFilterOutputStream(new QuickTimeCompositeAtomWriteOutputStream(this.compositeStream.imageOutputStream));
            headerOut.writeInt((int)this.getSize());
            headerOut.writeType(this.type);
            for (QuickTimeAtom childAtom : this.children) {
                childAtom.finish();
            }
            this.compositeStream.seekRelative(savedPosition);
            this.isFinished = true;
        }
    }

    @Override
    public long getSize() {
        long totalSize = 8L + this.dataOut.size();
        for (QuickTimeAtom childAtom : this.children) {
            totalSize += childAtom.getSize();
        }
        return totalSize;
    }
}

