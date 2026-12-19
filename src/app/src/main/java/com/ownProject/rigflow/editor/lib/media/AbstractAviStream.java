package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import javax.imageio.stream.ImageOutputStream;

public abstract class AbstractAviStream {
    protected ImageOutputStream imageOutputStream;
    protected long streamOffset;
    protected ArrayList<AviTrack> tracks = new ArrayList<>();

    protected final long getRelativeStreamPosition() throws IOException {
        return this.imageOutputStream.getStreamPosition() - this.streamOffset;
    }

    protected final void seekRelative(long position) throws IOException {
        this.imageOutputStream.seek(position + this.streamOffset);
    }

    protected static int typeToInt(String type) {
        byte[] asciiBytes = type.getBytes(StandardCharsets.US_ASCII);
        byte[] bytes = asciiBytes;
        return (asciiBytes[3] & 0xFF) << 24 | (bytes[2] & 0xFF) << 16 | (bytes[1] & 0xFF) << 8 | bytes[0] & 0xFF;
    }
}

