package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;

public abstract class QuickTimeAtom {
    protected String type;
    protected long offset;

    public QuickTimeAtom(QuickTimeStreamBase owner, String atomType) throws IOException {
        this.type = atomType;
        this.offset = owner.getRelativeStreamPosition();
    }

    public abstract void finish() throws IOException;

    public abstract long getSize();
}

