package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.utils.BufferUtils;
import java.nio.ByteBuffer;

public final class ApngFrameData {
    public final ByteBuffer pixels;
    public int delay;
    boolean isDelta;

    public ApngFrameData(int width, int height) {
        this.pixels = BufferUtils.newUnsafeByteBuffer(width * height << 2);
    }

    public void reset() {
        this.pixels.position(0);
        this.isDelta = false;
    }

    public boolean hasData() {
        return this.pixels.position() > 0;
    }
}

