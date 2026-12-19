package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import javax.imageio.stream.ImageOutputStream;

public class AbstractVideoCodecCore {
    private byte[] byteBuf = new byte[4];

    protected final void writeInt24LE(ImageOutputStream out, int rgb) throws IOException {
        this.byteBuf[2] = (byte)(rgb >>> 16);
        this.byteBuf[1] = (byte)(rgb >>> 8);
        this.byteBuf[0] = (byte)rgb;
        out.write(this.byteBuf, 0, 3);
    }

    protected final void writeInts24LE(ImageOutputStream out, int[] pixels, int off, int len) throws IOException {
        if (off < 0 || len < 0 || off + len > pixels.length || off + len < 0) {
            throw new IndexOutOfBoundsException("off < 0 || len < 0 || off + len > i.length!");
        }
        byte[] buf = this.byteBuf;
        for (int j = 0; j < len; ++j) {
            int pixel = pixels[off + j];
            buf[0] = (byte)pixel;
            buf[1] = (byte)(pixel >>> 8);
            buf[2] = (byte)(pixel >>> 16);
            out.write(buf, 0, 3);
        }
    }
}

