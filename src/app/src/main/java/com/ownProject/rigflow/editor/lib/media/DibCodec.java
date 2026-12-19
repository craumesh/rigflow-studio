package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.io.OutputStream;

public class DibCodec extends AbstractVideoCodec {
    private DibCodecBufByteArrayOutputStream arrayOutputStream;

    public DibCodec() {
        super(new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image", VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE)}, new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "DIB ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 4), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "DIB ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 8), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "DIB ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 24), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "DIB ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 32)});
    }

    @Override
    public final int process(MediaBuffer inBuffer, MediaBuffer outBuffer) {
        outBuffer.setMetaTo(inBuffer);
        outBuffer.mediaFormat = this.outputFormat;
        if (inBuffer.isFlag(CodecBufferFlag.DISCARD)) {
            return 0;
        }
        DibCodecBufByteArrayOutputStream outStream;
        if (outBuffer.sampleData instanceof byte[]) {
            outStream = new DibCodecBufByteArrayOutputStream((byte[])outBuffer.sampleData);
        } else {
            if (this.arrayOutputStream == null) {
                this.arrayOutputStream = new DibCodecBufByteArrayOutputStream(4096);
            }
            outStream = this.arrayOutputStream;
            outStream.reset();
        }
        MediaFormat outputFormat = this.outputFormat;
        int scanlineStride;
        Rectangle rectangle;
        if (inBuffer.sampleData instanceof BufferedImage) {
            BufferedImage imageData = (BufferedImage)inBuffer.sampleData;
            WritableRaster writableRaster = imageData.getRaster();
            scanlineStride = writableRaster.getSampleModel().getWidth();
            rectangle = writableRaster.getBounds();
            rectangle.x -= writableRaster.getSampleModelTranslateX();
            rectangle.y -= writableRaster.getSampleModelTranslateY();
            outBuffer.header = imageData.getColorModel();
        } else {
            rectangle = new Rectangle(0, 0, (Integer)outputFormat.get(VideoFormatKeys.WIDTH_KEY), (Integer)outputFormat.get(VideoFormatKeys.HEIGHT_KEY));
            scanlineStride = (Integer)outputFormat.get(VideoFormatKeys.WIDTH_KEY);
            outBuffer.header = null;
        }
        CodecBufferFlag bufferFlag;
        try {
            switch ((Integer)outputFormat.get(VideoFormatKeys.DEPTH_KEY)) {
                case 4:
                    byte[] pixels4 = this.getIndexed8(inBuffer);
                    if (pixels4 == null) {
                        bufferFlag = CodecBufferFlag.DISCARD;
                        outBuffer.setFlag(bufferFlag, true);
                        return 0;
                    }
                    this.writeKey4(outStream, pixels4, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                case 8:
                    byte[] pixels8 = this.getIndexed8(inBuffer);
                    if (pixels8 == null) {
                        bufferFlag = CodecBufferFlag.DISCARD;
                        outBuffer.setFlag(bufferFlag, true);
                        return 0;
                    }
                    this.writeKey8(outStream, pixels8, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                case 24:
                    int[] pixels24 = this.getRgb24(inBuffer);
                    if (pixels24 == null) {
                        bufferFlag = CodecBufferFlag.DISCARD;
                        outBuffer.setFlag(bufferFlag, true);
                        return 0;
                    }
                    this.writeKey24(outStream, pixels24, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                case 32:
                    int[] pixels32 = this.getArgb32(inBuffer);
                    if (pixels32 == null) {
                        bufferFlag = CodecBufferFlag.DISCARD;
                        outBuffer.setFlag(bufferFlag, true);
                        return 0;
                    }
                    this.writeKey32(outStream, pixels32, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                default:
                    bufferFlag = CodecBufferFlag.DISCARD;
                    outBuffer.setFlag(bufferFlag, true);
                    return 0;
            }
            bufferFlag = CodecBufferFlag.KEYFRAME;
            outBuffer.setFlag(bufferFlag, true);
            outBuffer.sampleData = outStream.getBuf();
            outBuffer.sampleCount = 1;
            outBuffer.offset = 0;
            DibCodecBufByteArrayOutputStream dibCodecBufByteArrayOutputStream = outStream;
            outBuffer.length = dibCodecBufByteArrayOutputStream.position;
            return 0;
        }
        catch (IOException e) {
            EditorGlobals.logWarning("DIB codec failed:", e);
            bufferFlag = CodecBufferFlag.DISCARD;
            outBuffer.setFlag(bufferFlag, true);
            return 1;
        }
    }

    private void writeKey4(OutputStream out, byte[] pixels, int width, int height, int pixelOffset, int scanlineStride) throws IOException {
        byte[] line = new byte[width];
        for (int y = (height - 1) * scanlineStride; y >= 0; y -= scanlineStride) {
            int srcX = pixelOffset;
            int dstX = 0;
            int srcEnd = pixelOffset + width;
            while (srcX < srcEnd) {
                line[dstX] = (byte)((pixels[y + srcX] & 0xF) << 4 | pixels[y + srcX + 1] & 0xF);
                srcX += 2;
                ++dstX;
            }
            out.write(line);
        }
    }

    private void writeKey8(OutputStream out, byte[] pixels, int width, int height, int pixelOffset, int scanlineStride) throws IOException {
        for (int y = (height - 1) * scanlineStride; y >= 0; y -= scanlineStride) {
            out.write(pixels, y + pixelOffset, width);
        }
    }

    private void writeKey24(OutputStream out, int[] pixels, int width, int height, int pixelOffset, int scanlineStride) throws IOException {
        int lineLength = width * 3;
        byte[] line = new byte[lineLength];
        for (int y = (height - 1) * scanlineStride + pixelOffset; y >= pixelOffset; y -= scanlineStride) {
            int dstX = 0;
            int srcX = 0;
            while (dstX < lineLength) {
                int pixel = pixels[y + srcX];
                line[dstX] = (byte)pixel;
                line[dstX + 1] = (byte)(pixel >> 8);
                line[dstX + 2] = (byte)(pixel >> 16);
                dstX += 3;
                ++srcX;
            }
            out.write(line);
        }
    }

    private void writeKey32(OutputStream out, int[] pixels, int width, int height, int pixelOffset, int scanlineStride) throws IOException {
        int lineLength = width << 2;
        byte[] line = new byte[lineLength];
        for (int y = (height - 1) * scanlineStride + pixelOffset; y >= pixelOffset; y -= scanlineStride) {
            int dstX = 0;
            int srcX = 0;
            while (dstX < lineLength) {
                int pixel = pixels[y + srcX];
                line[dstX] = (byte)pixel;
                line[dstX + 1] = (byte)(pixel >> 8);
                line[dstX + 2] = (byte)(pixel >> 16);
                line[dstX + 3] = (byte)(pixel >> 24);
                dstX += 4;
                ++srcX;
            }
            out.write(line);
        }
    }
}

