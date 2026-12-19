package com.ownProject.rigflow.editor.graphics;

import com.badlogic.gdx.graphics.Pixmap;
import java.awt.image.DataBuffer;
import java.nio.ByteBuffer;

public class PixmapDataBuffer extends DataBuffer {
    protected ByteBuffer pixels;

    public PixmapDataBuffer(Pixmap source) {
        super(DataBuffer.TYPE_INT, source.getWidth() * source.getHeight());
        this.setPixmap(source);
    }

    public final void setPixmap(Pixmap source) {
        if (this.getSize() != source.getWidth() * source.getHeight()) {
            throw new RuntimeException();
        }
        this.pixels = source.getPixels();
    }

    @Override
    public void setElem(int bank, int elementIndex, int elementValue) {
        this.pixels.putInt(elementIndex, elementValue);
    }

    @Override
    public int getElem(int bank, int elementIndex) {
        return this.pixels.getInt(elementIndex << 2);
    }
}

