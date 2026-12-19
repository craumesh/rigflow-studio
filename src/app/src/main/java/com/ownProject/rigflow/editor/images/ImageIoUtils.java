package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.graphics.PixmapDataBuffer;
import com.ownProject.rigflow.editor.graphics.PixmapRgbDataBuffer;
import com.ownProject.rigflow.editor.graphics.PixmapWritableRaster;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferByte;
import java.awt.image.DirectColorModel;
import java.awt.image.Raster;
import java.awt.image.SampleModel;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.stream.ImageInputStream;

public final class ImageIoUtils {
    private static final DirectColorModel rgbaColorModel = new DirectColorModel(32, -16777216, 0xFF0000, 65280, 255);
    private static final DirectColorModel rgbColorModel = new DirectColorModel(24, 0xFF0000, 65280, 255);

    public static Pixmap readPixmap(InputStream inputStream) throws IOException {
        BufferedImage bufferedImage = ImageIoUtils.readImage(inputStream);
        try {
            Pixmap pixmap = new Pixmap(bufferedImage.getWidth(), bufferedImage.getHeight(), Format.RGBA8888);
            byte[] pixels = ((DataBufferByte)bufferedImage.getRaster().getDataBuffer()).getData();
            pixmap.getPixels().put(pixels);
            pixmap.getPixels().position(0);
            return pixmap;
        }
        finally {
            StreamUtils.closeQuietly(inputStream);
            bufferedImage.flush();
        }
    }

    public static BufferedImage readImage(InputStream inputStream) throws IOException {
        ImageReader imageReader = null;
        ImageInputStream imageInputStream = ImageIO.createImageInputStream(inputStream);
        BufferedImage image;
        BufferedImage readImage;
        try {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInputStream);
            if (!readers.hasNext()) {
                throw new RuntimeException("Unknown image format.");
            }
            imageReader = readers.next();
            imageReader.setInput(imageInputStream, true, true);
            int width = imageReader.getWidth(0);
            int height = imageReader.getHeight(0);
            ColorSpace colorSpace = ColorSpace.getInstance(ColorSpace.CS_sRGB);
            int[] bits = new int[]{8, 8, 8, 8};
            ComponentColorModel colorModel = new ComponentColorModel(colorSpace, bits, true, false, Transparency.TRANSLUCENT, DataBuffer.TYPE_BYTE);
            int[] bandOffsets = new int[]{0, 1, 2, 3};
            WritableRaster raster = Raster.createInterleavedRaster(DataBuffer.TYPE_BYTE, width, height, width << 2, 4, bandOffsets, null);
            image = new BufferedImage(colorModel, raster, false, null);
            ImageReadParam readParam = imageReader.getDefaultReadParam();
            ImageTypeSpecifier rawImageType = imageReader.getRawImageType(0);
            if (rawImageType != null && rawImageType.getNumBands() == 4) {
                try {
                    readParam.setDestination(image);
                }
                catch (Throwable e) {
                    EditorGlobals.logDebug("", e);
                }
            }
            readImage = imageReader.read(0, readParam);
        }
        finally {
            if (imageReader != null) {
                try {
                    imageReader.dispose();
                }
                catch (Throwable ignored) {
                    // the image is already read; disposing the reader is best effort
                }
            }
            StreamUtils.closeQuietly(imageInputStream);
            StreamUtils.closeQuietly(inputStream);
        }
        if (readImage == null) {
            throw new RuntimeException("Error reading image.");
        }
        if (readImage != image) {
            Graphics graphics = image.getGraphics();
            graphics.drawImage(readImage, 0, 0, null);
            graphics.dispose();
            readImage.flush();
        }
        image.coerceData(true);
        return image;
    }

    public static BufferedImage toBufferedImage(Pixmap pixmap, boolean hasAlpha, BufferedImage bufferedImage) {
        DirectColorModel directColorModel = hasAlpha ? rgbaColorModel : rgbColorModel;
        if (bufferedImage != null) {
            if (bufferedImage.getWidth() == pixmap.getWidth() && bufferedImage.getHeight() == pixmap.getHeight() && bufferedImage.getColorModel() == directColorModel && bufferedImage.getRaster().getDataBuffer() instanceof PixmapDataBuffer) {
                ((PixmapDataBuffer)bufferedImage.getRaster().getDataBuffer()).setPixmap(pixmap);
                return bufferedImage;
            }
            bufferedImage.flush();
        }
        PixmapDataBuffer pixmapDataBuffer = hasAlpha ? new PixmapDataBuffer(pixmap) : new PixmapRgbDataBuffer(pixmap);
        SampleModel writableRaster = directColorModel.createCompatibleSampleModel(pixmap.getWidth(), pixmap.getHeight());
        PixmapWritableRaster pixmapWritableRaster = new PixmapWritableRaster(writableRaster, pixmapDataBuffer, new Point());
        return new BufferedImage(directColorModel, pixmapWritableRaster, false, null);
    }
}

