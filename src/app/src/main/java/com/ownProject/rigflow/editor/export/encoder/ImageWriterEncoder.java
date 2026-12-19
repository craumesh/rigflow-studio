package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.files.MultiOutputStream;
import com.ownProject.rigflow.editor.files.OptimizedByteArrayOutputStream;
import com.ownProject.rigflow.editor.images.ImageIoUtils;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

public abstract class ImageWriterEncoder extends ImageSequenceEncoder {
    private final boolean decodePreview;
    private final String formatName;
    private ImageExportOperation operation;
    private OptimizedByteArrayOutputStream previewBuffer;
    private ImageWriter imageWriter;
    private ImageWriteParam writeParam;
    private BufferedImage bufferedImage;

    public ImageWriterEncoder(String format, boolean shouldDecodePreview) {
        this.formatName = format;
        this.decodePreview = shouldDecodePreview;
    }

    @Override
    public final void begin(ImageExportOperation imageExportOperation, OutputStream output, int width, int height, int frameCount) throws IOException {
        OutputStream target = output;
        this.operation = imageExportOperation;
        if (this.decodePreview && imageExportOperation.isPreview) {
            if (this.previewBuffer == null) {
                this.previewBuffer = new OptimizedByteArrayOutputStream(32768);
            }
            target = new MultiOutputStream(this.previewBuffer, target);
        }
        MemoryCacheImageOutputStream memoryCacheImageOutputStream = new MemoryCacheImageOutputStream(target);
        if (memoryCacheImageOutputStream == null) {
            throw new RuntimeException("Unable to write OutputStream.");
        }
        Iterator<ImageWriter> imageWritersByFormatName = ImageIO.getImageWritersByFormatName(this.formatName);
        if (!imageWritersByFormatName.hasNext()) {
            throw new RuntimeException("Cannot write " + this.formatName + ".");
        }
        this.imageWriter = imageWritersByFormatName.next();
        this.imageWriter.setOutput(memoryCacheImageOutputStream);
        this.writeParam = this.imageWriter.getDefaultWriteParam();
        this.configureWriteParam(this.writeParam);
        if (!this.exportImage.isFilePerFrame()) {
            if (!this.imageWriter.canWriteSequence()) {
                throw new RuntimeException("Writer doesn't support writing an image sequence.");
            }
            this.imageWriter.prepareWriteSequence(null);
        }
    }

    public abstract void configureWriteParam(ImageWriteParam param);

    @Override
    public final void writeFrame(Pixmap pixmap, String name, int frame, int endFrame) throws IOException {
        this.bufferedImage = ImageIoUtils.toBufferedImage(pixmap, false, this.bufferedImage);
        IIOImage image = new IIOImage(this.bufferedImage, null, null);
        if (this.exportImage.isFilePerFrame()) {
            this.imageWriter.write(null, image, this.writeParam);
        } else {
            this.imageWriter.writeToSequence(image, this.writeParam);
        }
        if (this.decodePreview && this.operation.isPreview) {
            BufferedImage bufferedImage = ImageIoUtils.readImage(new ByteArrayInputStream(this.previewBuffer.getBuf(), 0, this.previewBuffer.size()));
            this.previewBuffer.reset();
            try {
                byte[] pixels = ((DataBufferByte)bufferedImage.getRaster().getDataBuffer()).getData();
                pixmap.getPixels().put(pixels);
                pixmap.getPixels().position(0);
            }
            finally {
                bufferedImage.flush();
            }
        }
    }

    @Override
    public final void finish() throws IOException {
        if (this.imageWriter != null) {
            if (!this.exportImage.isFilePerFrame()) {
                this.imageWriter.endWriteSequence();
            }
            this.imageWriter.dispose();
        }
        this.operation = null;
        this.imageWriter = null;
        this.writeParam = null;
    }

    @Override
    public void close() throws IOException {
        this.finish();
        if (this.bufferedImage != null) {
            this.bufferedImage.flush();
            this.bufferedImage = null;
        }
        this.previewBuffer = null;
    }

    @Override
    public final Color getColor() {
        return this.exportImage.background;
    }
}

