package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.playback.AnimationPlaybackController;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;

public abstract class ImageSequenceEncoder implements Closeable {
    public ExportImage exportImage;

    public Color getColor() {
        return this.exportImage.background;
    }

    public abstract void begin(ImageExportOperation operation, OutputStream output, int width, int height, int frameCount) throws IOException;

    public void writeAudio(AnimationPlaybackController controller, float startTime, float endTime) throws IOException {
    }

    public abstract void writeFrame(Pixmap pixmap, String name, int frame, int endFrame) throws IOException;

    public abstract void finish() throws IOException;

    public abstract String getExtension();

    public long getHeaderSize() {
        return 0L;
    }
}

