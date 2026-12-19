package com.ownProject.rigflow.editor.graphics;
import com.badlogic.gdx.graphics.Pixmap;

public final class PixmapRgbDataBuffer extends PixmapDataBuffer {
    public PixmapRgbDataBuffer(Pixmap pixmap) {
        super(pixmap);
    }

    @Override
    public int getElem(int bank, int elementIndex) {
        return this.pixels.getInt(elementIndex << 2) >> 8;
    }
}

