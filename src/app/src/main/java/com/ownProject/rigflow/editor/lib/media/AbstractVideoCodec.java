package com.ownProject.rigflow.editor.lib.media;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferInt;
import java.awt.image.DataBufferShort;
import java.awt.image.DataBufferUShort;
import java.awt.image.DirectColorModel;
import java.io.IOException;
import javax.imageio.stream.ImageOutputStream;

public abstract class AbstractVideoCodec extends AbstractCodec {
    private BufferedImage imageConverter;
    private int[] rgbPixels = new int[0];
    private byte[] int24Bytes = new byte[4];

    public AbstractVideoCodec(MediaFormat[] supportedInputFormats, MediaFormat[] supportedOutputFormats) {
        super(supportedInputFormats, supportedOutputFormats);
    }

    protected final byte[] getIndexed8(MediaBuffer mediaBuffer) {
        if (mediaBuffer.sampleData instanceof byte[]) {
            return (byte[])mediaBuffer.sampleData;
        }
        if (mediaBuffer.sampleData instanceof BufferedImage) {
            BufferedImage image = (BufferedImage)mediaBuffer.sampleData;
            if (image.getRaster().getDataBuffer() instanceof DataBufferByte) {
                return ((DataBufferByte)image.getRaster().getDataBuffer()).getData();
            }
        }
        return null;
    }

    protected final short[] getRgb15(MediaBuffer mediaBuffer) {
        if (mediaBuffer.sampleData instanceof int[]) {
            return (short[])mediaBuffer.sampleData;
        }
        if (mediaBuffer.sampleData instanceof BufferedImage) {
            BufferedImage sampleData = (BufferedImage)mediaBuffer.sampleData;
            if (sampleData.getColorModel() instanceof DirectColorModel) {
                sampleData.getColorModel();
                if (sampleData.getRaster().getDataBuffer() instanceof DataBufferShort) {
                    return ((DataBufferShort)sampleData.getRaster().getDataBuffer()).getData();
                }
                if (sampleData.getRaster().getDataBuffer() instanceof DataBufferUShort) {
                    return ((DataBufferUShort)sampleData.getRaster().getDataBuffer()).getData();
                }
            }
            if (this.imageConverter == null) {
                int width = (Integer)this.outputFormat.get(VideoFormatKeys.WIDTH_KEY);
                int height = (Integer)this.outputFormat.get(VideoFormatKeys.HEIGHT_KEY);
                this.imageConverter = new BufferedImage(width, height, BufferedImage.TYPE_USHORT_555_RGB);
            }
            Graphics2D graphics = this.imageConverter.createGraphics();
            graphics.drawImage(sampleData, 0, 0, null);
            graphics.dispose();
            return ((DataBufferShort)this.imageConverter.getRaster().getDataBuffer()).getData();
        }
        return null;
    }

    protected final int[] getRgb24(MediaBuffer mediaBuffer) {
        if (mediaBuffer.sampleData instanceof int[]) {
            return (int[])mediaBuffer.sampleData;
        }
        if (mediaBuffer.sampleData instanceof BufferedImage) {
            BufferedImage sampleData = (BufferedImage)mediaBuffer.sampleData;
            if (sampleData.getColorModel() instanceof DirectColorModel) {
                DirectColorModel colorModel = (DirectColorModel)sampleData.getColorModel();
                if (colorModel.getBlueMask() == 255 && colorModel.getGreenMask() == 65280 && colorModel.getRedMask() == 0xFF0000 && sampleData.getRaster().getDataBuffer() instanceof DataBufferInt) {
                    return ((DataBufferInt)sampleData.getRaster().getDataBuffer()).getData();
                }
            }
            MediaFormat outputFormat = this.outputFormat;
            int width = (Integer)outputFormat.get(VideoFormatKeys.WIDTH_KEY);
            int height = (Integer)outputFormat.get(VideoFormatKeys.HEIGHT_KEY);
            if (this.rgbPixels.length < width * height) {
                this.rgbPixels = new int[width * height];
            }
            return sampleData.getRGB(0, 0, width, height, this.rgbPixels, 0, width);
        }
        return null;
    }

    protected final int[] getArgb32(MediaBuffer mediaBuffer) {
        if (mediaBuffer.sampleData instanceof int[]) {
            return (int[])mediaBuffer.sampleData;
        }
        if (mediaBuffer.sampleData instanceof BufferedImage) {
            BufferedImage sampleData = (BufferedImage)mediaBuffer.sampleData;
            if (sampleData.getColorModel() instanceof DirectColorModel) {
                DirectColorModel colorModel = (DirectColorModel)sampleData.getColorModel();
                if (colorModel.getBlueMask() == 255 && colorModel.getGreenMask() == 65280 && colorModel.getRedMask() == 0xFF0000 && colorModel.getAlphaMask() == -16777216 && sampleData.getRaster().getDataBuffer() instanceof DataBufferInt) {
                    return ((DataBufferInt)sampleData.getRaster().getDataBuffer()).getData();
                }
            }
            MediaFormat outputFormat = this.outputFormat;
            int width = (Integer)outputFormat.get(VideoFormatKeys.WIDTH_KEY);
            int height = (Integer)outputFormat.get(VideoFormatKeys.HEIGHT_KEY);
            if (this.rgbPixels.length < width * height) {
                this.rgbPixels = new int[width * height];
            }
            return sampleData.getRGB(0, 0, width, height, this.rgbPixels, 0, width);
        }
        return null;
    }

    protected final void writeInt24(ImageOutputStream imageOutputStream, int value) throws IOException {
        this.int24Bytes[0] = (byte)(value >>> 16);
        this.int24Bytes[1] = (byte)(value >>> 8);
        this.int24Bytes[2] = (byte)value;
        imageOutputStream.write(this.int24Bytes, 0, 3);
    }

    protected final void writeInts24(ImageOutputStream imageOutputStream, int[] ints, int offset, int length) throws IOException {
        if (offset < 0 || length < 0 || offset + length > ints.length || offset + length < 0) {
            throw new IndexOutOfBoundsException("off < 0 || len < 0 || off + len > i.length!");
        }
        byte[] bytes = new byte[length * 3];
        int byteIndex = 0;
        for (int j = 0; j < length; ++j) {
            int pixel = ints[offset + j];
            bytes[byteIndex++] = (byte)(pixel >>> 16);
            bytes[byteIndex++] = (byte)(pixel >>> 8);
            bytes[byteIndex++] = (byte)pixel;
        }
        imageOutputStream.write(bytes, 0, length * 3);
    }
}

