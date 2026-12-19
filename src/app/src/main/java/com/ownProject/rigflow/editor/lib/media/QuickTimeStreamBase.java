package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import javax.imageio.stream.ImageOutputStream;

public class QuickTimeStreamBase {
    protected ImageOutputStream imageOutputStream;
    protected long streamOffset;
    protected QuickTimeCompositeAtom mdatAtom;
    protected long mdatOffset;
    protected QuickTimeSubCompositeAtom moovAtom;
    protected Date creationTime;
    protected long movieTimeScale = 600L;
    protected ArrayList<QuickTimeTrack> tracks = new ArrayList<>();
    protected int state = QuickTimeStreamStates.REALIZED;

    protected final long getRelativeStreamPosition() throws IOException {
        return this.imageOutputStream.getStreamPosition() - this.streamOffset;
    }

    protected final void seekRelative(long position) throws IOException {
        this.imageOutputStream.seek(position + this.streamOffset);
    }
}

