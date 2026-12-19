package com.ownProject.rigflow.editor.graphics;

import java.awt.Point;
import java.awt.image.DataBuffer;
import java.awt.image.SampleModel;
import java.awt.image.WritableRaster;

public final class PixmapWritableRaster extends WritableRaster {
    public PixmapWritableRaster(SampleModel sampleModel, DataBuffer dataBuffer, Point point) {
        super(sampleModel, dataBuffer, point);
    }
}

