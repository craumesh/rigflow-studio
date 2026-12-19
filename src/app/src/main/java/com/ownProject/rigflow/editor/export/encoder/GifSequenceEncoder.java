package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.lib.gif.GifEncoder;
import com.ownProject.rigflow.editor.lib.gif.GifFrame;
import com.ownProject.rigflow.editor.lib.gif.GifWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;

public final class GifSequenceEncoder extends ImageSequenceEncoder {
    private final GifEncoder gifEncoder = new GifEncoder();
    private ImageExportOperation imageExportOperation;

    @Override
    public Color getColor() {
        ExportGif settings = (ExportGif)this.exportImage;
        if (!settings.transparency && settings.alphaThreshold == 0 && settings.alphaDither == 0.0f) {
            return settings.background;
        }
        return Color.CLEAR;
    }

    @Override
    public void begin(ImageExportOperation operation, OutputStream outputStream, int width, int height, int frameCount) throws IOException {
        this.imageExportOperation = operation;
        ExportGif settings = (ExportGif)this.exportImage;
        int repeat = settings.repeat;
        Color color = settings.background;
        boolean isTransparent = settings.transparency;
        float alphaDither = settings.alphaDither / 100.0f;
        int alphaThreshold = settings.alphaThreshold;
        float colorDither = settings.colorDither / 100.0f;
        int maxColors = settings.colors;
        int speed = 11 - settings.quality;
        GifEncoder encoder = this.gifEncoder;
        if (alphaThreshold < 0 || alphaThreshold > 255) {
            throw new IllegalArgumentException("alphaThreshold must be >= 0 and <= 255: " + alphaThreshold);
        }
        if (colorDither < 0.0f || colorDither > 1.0f) {
            throw new IllegalArgumentException("colorDither must be >= 0 and <= 1: " + colorDither);
        }
        if (speed < 1 || speed > 10) {
            throw new IllegalArgumentException("speed must be >= 1 and <= 10: " + speed);
        }
        if (maxColors < 2 || maxColors > 256) {
            throw new IllegalArgumentException("maxColors must be >= 2 and <= 256: " + maxColors);
        }
        if (!isTransparent && color == null) {
            throw new IllegalArgumentException("backgroundColor cannot be null when transparency is false.");
        }
        encoder.imageExportOperation = operation;
        encoder.width = width;
        encoder.height = height;
        encoder.speed = speed;
        encoder.colorDither = colorDither;
        encoder.isTransparent = isTransparent;
        encoder.backgroundColor = color;
        encoder.repeat = repeat;
        float ditherRange = (255 - alphaThreshold) * alphaDither;
        int thresholdCount = encoder.alphaThresholds.length;
        for (int j = 0; j < thresholdCount; ++j) {
            encoder.alphaThresholds[j] = Math.round(alphaThreshold + ditherRange * GifEncoder.DITHER_MATRIX[j]);
        }
        if (encoder.indexedPixels == null || encoder.indexedPixels.length != width * height) {
            encoder.indexedPixels = new byte[width * height];
            encoder.importanceMap = new byte[width * height];
            if (encoder.previousFrame != null) {
                BufferUtils.disposeUnsafeByteBuffer(encoder.previousFrame.pixels);
                BufferUtils.disposeUnsafeByteBuffer(encoder.currentFrame.pixels);
                BufferUtils.disposeUnsafeByteBuffer(encoder.nextFrame.pixels);
            }
            encoder.previousFrame = new GifFrame(width, height);
            encoder.currentFrame = new GifFrame(width, height);
            encoder.nextFrame = new GifFrame(width, height);
        } else {
            encoder.previousFrame.reset();
            encoder.currentFrame.reset();
            encoder.nextFrame.reset();
        }
        byte[] globalColorTable = null;
        GifWriter writer = encoder.gifWriter;
        if (outputStream == null) {
            throw new IllegalArgumentException("out cannot be null.");
        }
        if (width <= 0 || width > 65535) {
            throw new IllegalArgumentException("totalWidth must be > 0 and <= 65535: " + width);
        }
        if (height <= 0 || height > 65535) {
            throw new IllegalArgumentException("totalHeight must be > 0 and <= 65535: " + height);
        }
        if (globalColorTable == null) {
            writer.globalColorTableBits = 0;
        } else {
            int colorCount = globalColorTable.length / 3;
            if (!GifWriter.isPowerOfTwo(colorCount)) {
                throw new IllegalArgumentException("gct length / 3 must be a power of 2: " + colorCount);
            }
            writer.globalColorTableBits = Integer.bitCount(colorCount - 1);
            if (writer.globalColorTableBits < 1 || writer.globalColorTableBits > 8) {
                throw new IllegalArgumentException("gct length / 3 must be >= 2 and <= 256: " + colorCount);
            }
        }
        if (repeat < 0 || repeat > 65535) {
            throw new IllegalArgumentException("repeat must be >= 0 and <= 65535: " + repeat);
        }
        writer.output = outputStream;
        writer.width = width;
        writer.height = height;
        writer.writeString("GIF89a");
        writer.writeShort(writer.width);
        writer.writeShort(writer.height);
        if (writer.globalColorTableBits == 0) {
            writer.output.write(112);
        } else {
            writer.output.write(0xF0 | writer.globalColorTableBits - 1);
        }
        writer.output.write(0);
        writer.output.write(0);
        if (globalColorTable != null) {
            writer.writeBytes(globalColorTable);
        }
        if (repeat == 0) {
            writer.writeNetscapeExtension(0);
        } else if (repeat > 1) {
            writer.writeNetscapeExtension(repeat - 1);
        }
        encoder.quantizer.speed = speed;
        encoder.quantizer.maxColors = maxColors;
        if (settings.isSingleFile() && settings.isCurrentExport()) {
            this.gifEncoder.setFps(1.0f / settings.animationPause);
        } else if (settings.isCurrentExport()) {
            this.gifEncoder.setFps(0.0f);
        } else {
            this.gifEncoder.setFps(settings.fps);
        }
    }

    @Override
    public void writeFrame(Pixmap pixmap, String name, int frame, int endFrame) throws IOException {
        GifEncoder encoder = this.gifEncoder;
        boolean isPreview = this.imageExportOperation.isPreview;
        ByteBuffer buffer = pixmap.getPixels();
        int frameDelay = encoder.frameDelay;
        if (encoder.quantizer == null) {
            throw new IllegalStateException("GIF writing has been closed.");
        }
        if (buffer.capacity() != encoder.width * encoder.height << 2) {
            throw new IllegalArgumentException("Byte buffer must have " + encoder.width + " * " + encoder.height + " * 4 bytes: " + buffer.capacity());
        }
        encoder.nextFrame.delay = frameDelay;
        buffer.position(0);
        encoder.nextFrame.pixels.put(buffer);
        buffer.position(0);
        encoder.applyAlpha(encoder.nextFrame.pixels);
        if (isPreview) {
            encoder.nextFrame.quantizedOutput = buffer;
        }
        if (encoder.currentFrame.hasPixels() && encoder.writeCurrentFrame()) {
            GifFrame currentFrame = encoder.currentFrame;
            encoder.currentFrame = encoder.nextFrame;
            encoder.nextFrame = currentFrame;
            currentFrame.reset();
        } else {
            GifFrame previousFrame = encoder.previousFrame;
            encoder.previousFrame = encoder.currentFrame;
            encoder.currentFrame = encoder.nextFrame;
            encoder.nextFrame = previousFrame;
            previousFrame.reset();
        }
    }

    @Override
    public void finish() throws IOException {
        GifEncoder encoder = this.gifEncoder;
        if (encoder.imageExportOperation != null) {
            if (!encoder.imageExportOperation.isCancelled()) {
                if (!encoder.currentFrame.hasPixels()) {
                    throw new IllegalStateException("No frames were added.");
                }
                encoder.writeCurrentFrame();
            }
            encoder.gifWriter.close();
            encoder.imageExportOperation = null;
        }
    }

    @Override
    public void close() throws IOException {
        GifEncoder encoder = this.gifEncoder;
        if (encoder.quantizer != null) {
            StreamUtils.closeQuietly(encoder.gifWriter);
            if (encoder.previousFrame != null) {
                GifFrame frame = encoder.previousFrame;
                BufferUtils.disposeUnsafeByteBuffer(frame.pixels);
                frame = encoder.currentFrame;
                BufferUtils.disposeUnsafeByteBuffer(frame.pixels);
                frame = encoder.nextFrame;
                BufferUtils.disposeUnsafeByteBuffer(frame.pixels);
            }
            encoder.quantizer = null;
        }
    }

    @Override
    public String getExtension() {
        return ".gif";
    }
}

