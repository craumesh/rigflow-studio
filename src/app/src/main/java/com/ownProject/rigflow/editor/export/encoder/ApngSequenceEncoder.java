package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.BufferUtils;
import com.ownProject.rigflow.editor.export.ExportApng;
import com.ownProject.rigflow.editor.export.ExportOperation;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;

public final class ApngSequenceEncoder extends ImageSequenceEncoder {
    private final ApngFrameWriter frameWriter = new ApngFrameWriter();

    @Override
    public void begin(ImageExportOperation operation, OutputStream out, int width, int height, int frameCount) throws IOException {
        ExportApng settings = (ExportApng)this.exportImage;
        int plays = settings.repeat;
        int compression = settings.compression;
        ExportOperation exportOperation = operation;
        ApngFrameWriter writer = this.frameWriter;
        writer.exportOperation = exportOperation;
        writer.width = width;
        writer.height = height;
        PngEncoder pngEncoder = writer.pngEncoder;
        if (compression < 0 || compression > 9) {
            throw new IllegalArgumentException("compression must be >= 9 and <= 9");
        }
        pngEncoder.deflater.setLevel(compression);
        pngEncoder.start(exportOperation, out, width, height, compression, false);
        // acTL chunk: frame count and play count
        pngEncoder.pngChunkWriter.writeInt(1633899596);
        pngEncoder.pngChunkWriter.writeInt(frameCount);
        pngEncoder.pngChunkWriter.writeInt(plays);
        pngEncoder.pngChunkWriter.endChunk(pngEncoder.dataOutputStream);
        if (writer.currentFrame == null || writer.currentFrame.pixels.capacity() < width * height << 2) {
            if (writer.canvas != null) {
                BufferUtils.disposeUnsafeByteBuffer(writer.canvas.pixels);
                BufferUtils.disposeUnsafeByteBuffer(writer.currentFrame.pixels);
                BufferUtils.disposeUnsafeByteBuffer(writer.nextFrame.pixels);
            }
            writer.canvas = new ApngFrameData(width, height);
            writer.currentFrame = new ApngFrameData(width, height);
            writer.nextFrame = new ApngFrameData(width, height);
        } else {
            writer.canvas.reset();
            writer.currentFrame.reset();
            writer.nextFrame.reset();
        }
    }

    @Override
    public void writeFrame(Pixmap pixmap, String name, int frame, int endFrame) throws IOException {
        ExportApng settings = (ExportApng)this.exportImage;
        int frameDelay = settings.isSingleFile() && settings.isCurrentExport() ? (int)(settings.animationPause * 1000.0f) : (settings.isCurrentExport() ? 0 : (int)(1000.0f / settings.fps));
        ByteBuffer pixels = pixmap.getPixels();
        ApngFrameWriter writer = this.frameWriter;
        writer.nextFrame.delay = frameDelay;
        pixels.position(0);
        writer.nextFrame.pixels.put(pixels);
        pixels.position(0);
        if (writer.currentFrame.hasData()) {
            writer.writeFrame();
        }
        ApngFrameData swap = writer.currentFrame;
        writer.currentFrame = writer.nextFrame;
        writer.nextFrame = swap;
        swap.reset();
    }

    @Override
    public void finish() throws IOException {
        ApngFrameWriter writer = this.frameWriter;
        if (writer.exportOperation != null) {
            if (!writer.exportOperation.isCancelled()) {
                if (!writer.currentFrame.hasData()) {
                    throw new IllegalStateException("No frames were added.");
                }
                writer.writeFrame();
            }
            writer.pngEncoder.end();
            writer.exportOperation = null;
        }
    }

    @Override
    public void close() throws IOException {
        ApngFrameWriter writer = this.frameWriter;
        ApngFrameData frame = writer.canvas;
        BufferUtils.disposeUnsafeByteBuffer(frame.pixels);
        frame = writer.currentFrame;
        BufferUtils.disposeUnsafeByteBuffer(frame.pixels);
        frame = writer.nextFrame;
        BufferUtils.disposeUnsafeByteBuffer(frame.pixels);
        writer.pngEncoder.close();
    }

    @Override
    public Color getColor() {
        return ((ExportApng)this.exportImage).background == null ? Color.CLEAR : ((ExportApng)this.exportImage).background;
    }

    @Override
    public String getExtension() {
        return ".png";
    }
}

