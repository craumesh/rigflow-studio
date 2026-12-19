package com.ownProject.rigflow.editor.lib.gif;

import com.badlogic.gdx.utils.BufferUtils;
import java.nio.ByteBuffer;

public final class GifFrame {
    public final ByteBuffer pixels;
    public int delay;
    boolean coversPrevious;
    public ByteBuffer quantizedOutput;

    public GifFrame(int width, int height) {
        this.pixels = BufferUtils.newUnsafeByteBuffer(width * height << 2);
    }

    public void reset() {
        this.pixels.position(0);
        this.coversPrevious = false;
    }

    public boolean hasPixels() {
        return this.pixels.position() > 0;
    }
}

