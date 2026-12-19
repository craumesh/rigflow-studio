package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.io.OutputStream;

public class QuickTimeAnimationCodec extends AbstractVideoCodec {
    private DibCodecBufByteArrayOutputStream arrayOutputStream;

    public QuickTimeAnimationCodec() {
        super(new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image")}, new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "raw ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 8), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "raw ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 16), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "raw ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 24), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "raw ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 32)});
    }

    private void writeKey8(OutputStream outputStream, byte[] data, int width, int height, int startOffset, int scanlineStride) throws IOException {
        int ymax = startOffset + height * scanlineStride;
        for (int j = startOffset; j < ymax; j += scanlineStride) {
            outputStream.write(data, j, width);
        }
    }

    private void writeKey16(OutputStream outputStream, short[] data, int width, int height, int startOffset, int scanlineStride) throws IOException {
        byte[] bytes = new byte[width << 1];
        int ymax = startOffset + height * scanlineStride;
        for (int j = startOffset; j < ymax; j += scanlineStride) {
            int x = 0;
            int byteIndex = 0;
            while (x < width) {
                short s = data[j + x];
                bytes[byteIndex] = (byte)(s >> 8);
                bytes[byteIndex + 1] = (byte)s;
                ++x;
                byteIndex += 2;
            }
            outputStream.write(bytes, 0, bytes.length);
        }
    }

    private void writeKey24(OutputStream outputStream, int[] data, int width, int height, int startOffset, int scanlineStride) throws IOException {
        byte[] bytes = new byte[width * 3];
        int ymax = startOffset + height * scanlineStride;
        for (int j = startOffset; j < ymax; j += scanlineStride) {
            int x = 0;
            int byteIndex = 0;
            while (x < width) {
                int pixel = data[j + x];
                bytes[byteIndex] = (byte)(pixel >> 16);
                bytes[byteIndex + 1] = (byte)(pixel >> 8);
                bytes[byteIndex + 2] = (byte)pixel;
                ++x;
                byteIndex += 3;
            }
            outputStream.write(bytes, 0, bytes.length);
        }
    }

    private void writeKey32(OutputStream outputStream, int[] data, int width, int height, int startOffset, int scanlineStride) throws IOException {
        byte[] bytes = new byte[width << 2];
        int ymax = startOffset + height * scanlineStride;
        for (int j = startOffset; j < ymax; j += scanlineStride) {
            int x = 0;
            int byteIndex = 0;
            while (x < width) {
                int pixel = data[j + x];
                bytes[byteIndex] = (byte)(pixel >> 24);
                bytes[byteIndex + 1] = (byte)(pixel >> 16);
                bytes[byteIndex + 2] = (byte)(pixel >> 8);
                bytes[byteIndex + 3] = (byte)pixel;
                ++x;
                byteIndex += 4;
            }
            outputStream.write(bytes, 0, bytes.length);
        }
    }

    @Override
    public final int process(MediaBuffer in, MediaBuffer out) {
        out.setMetaTo(in);
        if (in.isFlag(CodecBufferFlag.DISCARD)) {
            return 0;
        }
        out.mediaFormat = this.outputFormat;
        DibCodecBufByteArrayOutputStream outputBytes;
        if (out.sampleData instanceof byte[]) {
            outputBytes = new DibCodecBufByteArrayOutputStream((byte[])out.sampleData);
        } else {
            if (this.arrayOutputStream == null) {
                this.arrayOutputStream = new DibCodecBufByteArrayOutputStream(4096);
            }
            outputBytes = this.arrayOutputStream;
            outputBytes.reset();
        }
        MediaFormat format = this.outputFormat;
        Rectangle rectangle;
        int scanlineStride;
        if (in.sampleData instanceof BufferedImage) {
            WritableRaster writableRaster = ((BufferedImage)in.sampleData).getRaster();
            scanlineStride = writableRaster.getSampleModel().getWidth();
            rectangle = writableRaster.getBounds();
            rectangle.x -= writableRaster.getSampleModelTranslateX();
            rectangle.y -= writableRaster.getSampleModelTranslateY();
        } else {
            rectangle = new Rectangle(0, 0, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY));
            scanlineStride = (Integer)format.get(VideoFormatKeys.WIDTH_KEY);
        }
        try {
            switch ((Integer)format.get(VideoFormatKeys.DEPTH_KEY)) {
                case 8:
                    this.writeKey8(outputBytes, this.getIndexed8(in), rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                case 16:
                    this.writeKey16(outputBytes, this.getRgb15(in), rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                case 24:
                    this.writeKey24(outputBytes, this.getRgb24(in), rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                case 32:
                    this.writeKey32(outputBytes, this.getArgb32(in), rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                    break;
                default:
                    out.setFlag(CodecBufferFlag.DISCARD, true);
                    return 1;
            }
            out.mediaFormat = this.outputFormat;
            out.sampleCount = 1;
            out.setFlag(CodecBufferFlag.KEYFRAME, true);
            out.sampleData = outputBytes.getBuf();
            out.offset = 0;
            DibCodecBufByteArrayOutputStream dibCodecBufByteArrayOutputStream = outputBytes;
            out.length = dibCodecBufByteArrayOutputStream.position;
            return 0;
        }
        catch (IOException e) {
            EditorGlobals.logWarning("Raw codec failed: ", e);
            out.setFlag(CodecBufferFlag.DISCARD, true);
            return 1;
        }
    }
}

