package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import java.io.IOException;
import java.io.OutputStream;

public final class PngSequenceEncoder extends ImageSequenceEncoder {
    private final PngEncoder pngEncoder = new PngEncoder();

    @Override
    public void begin(ImageExportOperation operation, OutputStream outputStream, int width, int height, int frameCount) throws IOException {
        this.pngEncoder.start(operation, outputStream, width, height, ((ExportPng)this.exportImage).packAtlas != null ? 0 : ((ExportPng)this.exportImage).compression, false);
    }

    @Override
    public void writeFrame(Pixmap pixmap, String name, int frame, int endFrame) throws IOException {
        this.pngEncoder.writeImage(pixmap.getPixels());
    }

    @Override
    public void finish() throws IOException {
        this.pngEncoder.end();
    }

    @Override
    public void close() throws IOException {
        this.pngEncoder.close();
    }

    @Override
    public Color getColor() {
        return ((ExportPng)this.exportImage).background == null ? Color.CLEAR : ((ExportPng)this.exportImage).background;
    }

    @Override
    public String getExtension() {
        return ".png";
    }
}

