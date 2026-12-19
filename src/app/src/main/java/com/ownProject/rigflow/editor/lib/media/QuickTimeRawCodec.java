package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.nio.ByteOrder;
import javax.imageio.stream.ImageOutputStream;

public class QuickTimeRawCodec extends AbstractVideoCodec {
    private Object previousPixels;
    private int frameCounter;
    private ByteArrayImageOutputStream byteArrayImageOutputStream;

    public QuickTimeRawCodec() {
        super(new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image")}, new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "rle ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 8), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "rle ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 16), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "rle ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 24), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "rle ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 32)});
    }

    @Override
    public final MediaFormat setOutputFormat(MediaFormat format) {
        MediaFormat outputFormat = super.setOutputFormat(format);
        return new MediaFormat(VideoFormatKeys.KEY_FRAME_INTERVAL_KEY, Math.max(1, ((Rational)outputFormat.get(VideoFormatKeys.FRAME_RATE_KEY)).intValue())).append(outputFormat);
    }

    @Override
    public final int process(MediaBuffer inputBuffer, MediaBuffer outputBuffer) {
        outputBuffer.setMetaTo(inputBuffer);
        if (inputBuffer.isFlag(CodecBufferFlag.DISCARD)) {
            return 0;
        }
        outputBuffer.mediaFormat = this.outputFormat;
        ByteArrayImageOutputStream outputStream;
        if (outputBuffer.sampleData instanceof byte[]) {
            outputStream = new ByteArrayImageOutputStream((byte[])outputBuffer.sampleData);
        } else {
            if (this.byteArrayImageOutputStream == null) {
                this.byteArrayImageOutputStream = new ByteArrayImageOutputStream(4096);
            }
            outputStream = this.byteArrayImageOutputStream;
            outputStream.clear();
        }
        MediaFormat format = this.outputFormat;
        int scanlineStride;
        Rectangle rectangle;
        if (inputBuffer.sampleData instanceof BufferedImage) {
            WritableRaster pixels = ((BufferedImage)inputBuffer.sampleData).getRaster();
            scanlineStride = pixels.getSampleModel().getWidth();
            rectangle = pixels.getBounds();
            rectangle.x -= pixels.getSampleModelTranslateX();
            rectangle.y -= pixels.getSampleModelTranslateY();
        } else {
            rectangle = new Rectangle(0, 0, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY));
            scanlineStride = (Integer)format.get(VideoFormatKeys.WIDTH_KEY);
        }
        boolean isKeyframe = this.frameCounter == 0 || this.frameCounter % (Integer)this.outputFormat.getOrDefault(VideoFormatKeys.KEY_FRAME_INTERVAL_KEY, ((Rational)this.outputFormat.get(VideoFormatKeys.FRAME_RATE_KEY)).intValue()) == 0;
        ++this.frameCounter;
        try {
            switch ((Integer)format.get(VideoFormatKeys.DEPTH_KEY)) {
                case 8:
                    byte[] indexedPixels = this.getIndexed8(inputBuffer);
                    if (indexedPixels == null) {
                        return 1;
                    }
                    if (isKeyframe || this.previousPixels == null) {
                        this.writeKey8(outputStream, indexedPixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, true);
                    } else {
                        this.writeDelta8(outputStream, indexedPixels, (byte[])this.previousPixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, false);
                    }
                    if (this.previousPixels == null) {
                        this.previousPixels = indexedPixels.clone();
                        break;
                    }
                    EditorGlobals.arrayCopy(indexedPixels, 0, this.previousPixels, 0, indexedPixels.length);
                    break;
                case 16:
                    short[] rgb15Pixels = this.getRgb15(inputBuffer);
                    if (rgb15Pixels == null) {
                        return 1;
                    }
                    if (isKeyframe || this.previousPixels == null) {
                        this.writeKey16(outputStream, rgb15Pixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, true);
                    } else {
                        this.writeDelta16(outputStream, rgb15Pixels, (short[])this.previousPixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, false);
                    }
                    if (this.previousPixels == null) {
                        this.previousPixels = rgb15Pixels.clone();
                        break;
                    }
                    EditorGlobals.arrayCopy(rgb15Pixels, 0, this.previousPixels, 0, rgb15Pixels.length);
                    break;
                case 24:
                    int[] rgb24Pixels = this.getRgb24(inputBuffer);
                    if (rgb24Pixels == null) {
                        return 1;
                    }
                    if (isKeyframe || this.previousPixels == null) {
                        this.writeKey24(outputStream, rgb24Pixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, true);
                    } else {
                        this.writeDelta24(outputStream, rgb24Pixels, (int[])this.previousPixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, false);
                    }
                    if (this.previousPixels == null) {
                        this.previousPixels = rgb24Pixels.clone();
                        break;
                    }
                    EditorGlobals.arrayCopy(rgb24Pixels, 0, this.previousPixels, 0, rgb24Pixels.length);
                    break;
                case 32:
                    int[] argb32Pixels = this.getArgb32(inputBuffer);
                    if (argb32Pixels == null) {
                        outputBuffer.setFlag(CodecBufferFlag.DISCARD, true);
                        return 1;
                    }
                    if (inputBuffer.isFlag(CodecBufferFlag.KEYFRAME) || this.previousPixels == null) {
                        this.writeKey32(outputStream, argb32Pixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, true);
                    } else {
                        this.writeDelta32(outputStream, argb32Pixels, (int[])this.previousPixels, rectangle.width, rectangle.height, rectangle.x + rectangle.y * scanlineStride, scanlineStride);
                        outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, false);
                    }
                    if (this.previousPixels == null) {
                        this.previousPixels = argb32Pixels.clone();
                        break;
                    }
                    EditorGlobals.arrayCopy(argb32Pixels, 0, this.previousPixels, 0, argb32Pixels.length);
                    break;
                default:
                    outputBuffer.setFlag(CodecBufferFlag.DISCARD, true);
                    return 1;
            }
            outputBuffer.mediaFormat = this.outputFormat;
            outputBuffer.sampleData = outputStream.getBuffer();
            outputBuffer.sampleCount = 1;
            outputBuffer.offset = 0;
            outputBuffer.length = (int)outputStream.getStreamPosition();
            return 0;
        }
        catch (IOException e) {
            EditorGlobals.logWarning("Animation codec failed: ", e);
            outputBuffer.setFlag(CodecBufferFlag.DISCARD, true);
            return 1;
        }
    }

    private void writeKey8(ImageOutputStream imageOutputStream, byte[] pixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        if (width % 4 != 0 || startOffset % 4 != 0 || scanlineStride % 4 != 0) {
            throw new UnsupportedOperationException("Conversion is not fully implemented yet.");
        }
        int[] ints = new int[pixels.length / 4];
        int byteIndex = 0;
        int intIndex = 0;
        while (byteIndex < pixels.length) {
            ints[intIndex] = (pixels[byteIndex] & 0xFF) << 24 | (pixels[byteIndex + 1] & 0xFF) << 16 | (pixels[byteIndex + 2] & 0xFF) << 8 | pixels[byteIndex + 3] & 0xFF;
            byteIndex += 4;
            ++intIndex;
        }
        this.writeKey32(imageOutputStream, ints, width / 4, height, startOffset / 4, scanlineStride / 4);
    }

    private void writeDelta8(ImageOutputStream imageOutputStream, byte[] pixels, byte[] prevPixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        if (width % 4 != 0 || startOffset % 4 != 0 || scanlineStride % 4 != 0) {
            throw new UnsupportedOperationException("Conversion is not fully implemented yet.");
        }
        imageOutputStream.setByteOrder(ByteOrder.BIG_ENDIAN);
        int[] ints = new int[pixels.length / 4];
        int byteIndex = 0;
        int intIndex = 0;
        while (byteIndex < pixels.length) {
            ints[intIndex] = (pixels[byteIndex] & 0xFF) << 24 | (pixels[byteIndex + 1] & 0xFF) << 16 | (pixels[byteIndex + 2] & 0xFF) << 8 | pixels[byteIndex + 3] & 0xFF;
            byteIndex += 4;
            ++intIndex;
        }
        int[] prevInts = new int[prevPixels.length / 4];
        intIndex = 0;
        int prevIntIndex = 0;
        while (intIndex < prevPixels.length) {
            prevInts[prevIntIndex] = (prevPixels[intIndex] & 0xFF) << 24 | (prevPixels[intIndex + 1] & 0xFF) << 16 | (prevPixels[intIndex + 2] & 0xFF) << 8 | prevPixels[intIndex + 3] & 0xFF;
            intIndex += 4;
            ++prevIntIndex;
        }
        this.writeDelta32(imageOutputStream, ints, prevInts, width / 4, height, startOffset / 4, scanlineStride / 4);
    }

    private void writeKey16(ImageOutputStream imageOutputStream, short[] pixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        imageOutputStream.setByteOrder(ByteOrder.BIG_ENDIAN);
        long headerPos = imageOutputStream.getStreamPosition();
        imageOutputStream.writeInt(0);
        imageOutputStream.writeShort(0);
        int ymax = startOffset + height * scanlineStride;
        for (int j = startOffset; j < ymax; j += scanlineStride) {
            int xymax = j + width;
            imageOutputStream.write(1);
            int literalCount = 0;
            int repeatCount = 0;
            int xy;
            for (xy = j; xy < xymax; ++xy) {
                short repeatedValue = pixels[xy];
                for (repeatCount = 0; xy < xymax && repeatCount < 127 && pixels[xy] == repeatedValue; ++xy, ++repeatCount) {
                }
                xy -= repeatCount;
                if (repeatCount < 2) {
                    if (++literalCount != 127) continue;
                    imageOutputStream.write(literalCount);
                    imageOutputStream.writeShorts(pixels, xy - literalCount + 1, literalCount);
                    literalCount = 0;
                    continue;
                }
                if (literalCount > 0) {
                    imageOutputStream.write(literalCount);
                    imageOutputStream.writeShorts(pixels, xy - literalCount, literalCount);
                    literalCount = 0;
                }
                imageOutputStream.write(-repeatCount);
                imageOutputStream.writeShort(repeatedValue);
                xy += repeatCount - 1;
            }
            if (literalCount > 0) {
                imageOutputStream.write(literalCount);
                imageOutputStream.writeShorts(pixels, xy - literalCount, literalCount);
                literalCount = 0;
            }
            imageOutputStream.write(-1);
        }
        long endPos = imageOutputStream.getStreamPosition();
        imageOutputStream.seek(headerPos);
        imageOutputStream.writeInt((int)(endPos - headerPos));
        imageOutputStream.seek(endPos);
    }

    private void writeDelta16(ImageOutputStream imageOutputStream, short[] pixels, short[] prevPixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        imageOutputStream.setByteOrder(ByteOrder.BIG_ENDIAN);
        int ymax = startOffset + height * scanlineStride;
        int scanIndex;
        int scanEnd;
        int ymin;
        firstChangedRowScan: for (ymin = startOffset; ymin < ymax; ymin += scanlineStride) {
            scanEnd = ymin + width;
            for (scanIndex = ymin; scanIndex < scanEnd; ++scanIndex) {
                if (pixels[scanIndex] != prevPixels[scanIndex]) break firstChangedRowScan;
            }
        }
        if (ymin == ymax) {
            imageOutputStream.writeInt(4);
            return;
        }
        lastChangedRowScan: while (ymax > ymin) {
            scanEnd = ymax - scanlineStride + width;
            for (scanIndex = ymax - scanlineStride; scanIndex < scanEnd; ++scanIndex) {
                if (pixels[scanIndex] != prevPixels[scanIndex]) break lastChangedRowScan;
            }
            ymax -= scanlineStride;
        }
        long headerPos = imageOutputStream.getStreamPosition();
        imageOutputStream.writeInt(0);
        if (ymin == startOffset && ymax == startOffset + height * scanlineStride) {
            imageOutputStream.writeShort(0);
        } else {
            imageOutputStream.writeShort(8);
            imageOutputStream.writeShort((ymin - startOffset) / scanlineStride);
            imageOutputStream.writeShort(0);
            imageOutputStream.writeShort((ymax - ymin + 1 - startOffset) / scanlineStride);
            imageOutputStream.writeShort(0);
        }
        for (int j = ymin; j < ymax; j += scanlineStride) {
            int xy = j;
            int xymax = j + width;
            int skipCount = 0;
            while (xy < xymax && pixels[xy] == prevPixels[xy]) {
                ++xy;
                ++skipCount;
            }
            if (skipCount == width) {
                imageOutputStream.write(1);
                imageOutputStream.write(-1);
                continue;
            }
            imageOutputStream.write(Math.min(255, skipCount + 1));
            skipCount -= Math.min(254, skipCount);
            while (skipCount > 0) {
                imageOutputStream.write(0);
                imageOutputStream.write(Math.min(255, skipCount + 1));
                skipCount -= Math.min(254, skipCount);
            }
            int literalCount = 0;
            int repeatCount = 0;
            while (xy < xymax) {
                skipCount = 0;
                while (xy < xymax && pixels[xy] == prevPixels[xy]) {
                    ++xy;
                    ++skipCount;
                }
                short repeatedValue = pixels[xy -= skipCount];
                for (repeatCount = 0; xy < xymax && repeatCount < 127 && pixels[xy] == repeatedValue; ++xy, ++repeatCount) {
                }
                if (skipCount < 2 && (xy -= repeatCount) + skipCount < xymax && repeatCount < 2) {
                    if (++literalCount == 127) {
                        imageOutputStream.write(literalCount);
                        imageOutputStream.writeShorts(pixels, xy - literalCount + 1, literalCount);
                        literalCount = 0;
                    }
                } else {
                    if (literalCount > 0) {
                        imageOutputStream.write(literalCount);
                        imageOutputStream.writeShorts(pixels, xy - literalCount, literalCount);
                        literalCount = 0;
                    }
                    if (xy + skipCount == xymax) {
                        xy += skipCount - 1;
                    } else if (skipCount >= repeatCount) {
                        xy += skipCount - 1;
                        while (skipCount > 0) {
                            imageOutputStream.write(0);
                            imageOutputStream.write(Math.min(255, skipCount + 1));
                            skipCount -= Math.min(254, skipCount);
                        }
                    } else {
                        imageOutputStream.write(-repeatCount);
                        imageOutputStream.writeShort(repeatedValue);
                        xy += repeatCount - 1;
                    }
                }
                ++xy;
            }
            if (literalCount > 0) {
                imageOutputStream.write(literalCount);
                imageOutputStream.writeShorts(pixels, xy - literalCount, literalCount);
                literalCount = 0;
            }
            imageOutputStream.write(-1);
        }
        long endPos = imageOutputStream.getStreamPosition();
        imageOutputStream.seek(headerPos);
        imageOutputStream.writeInt((int)(endPos - headerPos));
        imageOutputStream.seek(endPos);
    }

    private void writeKey24(ImageOutputStream imageOutputStream, int[] pixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        imageOutputStream.setByteOrder(ByteOrder.BIG_ENDIAN);
        long headerPos = imageOutputStream.getStreamPosition();
        imageOutputStream.writeInt(0);
        imageOutputStream.writeShort(0);
        int ymax = startOffset + height * scanlineStride;
        for (int j = startOffset; j < ymax; j += scanlineStride) {
            int xymax = j + width;
            imageOutputStream.write(1);
            int literalCount = 0;
            int repeatCount = 0;
            int xy;
            for (xy = j; xy < xymax; ++xy) {
                int repeatedValue = pixels[xy];
                for (repeatCount = 0; xy < xymax && repeatCount < 127 && pixels[xy] == repeatedValue; ++xy, ++repeatCount) {
                }
                xy -= repeatCount;
                if (repeatCount < 2) {
                    if (++literalCount <= 126) continue;
                    imageOutputStream.write(literalCount);
                    this.writeInts24(imageOutputStream, pixels, xy - literalCount + 1, literalCount);
                    literalCount = 0;
                    continue;
                }
                if (literalCount > 0) {
                    imageOutputStream.write(literalCount);
                    this.writeInts24(imageOutputStream, pixels, xy - literalCount, literalCount);
                    literalCount = 0;
                }
                imageOutputStream.write(-repeatCount);
                this.writeInt24(imageOutputStream, repeatedValue);
                xy += repeatCount - 1;
            }
            if (literalCount > 0) {
                imageOutputStream.write(literalCount);
                this.writeInts24(imageOutputStream, pixels, xy - literalCount, literalCount);
                literalCount = 0;
            }
            imageOutputStream.write(-1);
        }
        long endPos = imageOutputStream.getStreamPosition();
        imageOutputStream.seek(headerPos);
        imageOutputStream.writeInt((int)(endPos - headerPos));
        imageOutputStream.seek(endPos);
    }

    private void writeDelta24(ImageOutputStream imageOutputStream, int[] pixels, int[] prevPixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        imageOutputStream.setByteOrder(ByteOrder.BIG_ENDIAN);
        int ymax = startOffset + height * scanlineStride;
        int scanIndex;
        int scanEnd;
        int ymin;
        firstChangedRowScan: for (ymin = startOffset; ymin < ymax; ymin += scanlineStride) {
            scanEnd = ymin + width;
            for (scanIndex = ymin; scanIndex < scanEnd; ++scanIndex) {
                if (pixels[scanIndex] != prevPixels[scanIndex]) break firstChangedRowScan;
            }
        }
        if (ymin == ymax) {
            imageOutputStream.writeInt(4);
            return;
        }
        lastChangedRowScan: while (ymax > ymin) {
            scanEnd = ymax - scanlineStride + width;
            for (scanIndex = ymax - scanlineStride; scanIndex < scanEnd; ++scanIndex) {
                if (pixels[scanIndex] != prevPixels[scanIndex]) break lastChangedRowScan;
            }
            ymax -= scanlineStride;
        }
        long headerPos = imageOutputStream.getStreamPosition();
        imageOutputStream.writeInt(0);
        if (ymin == startOffset && ymax == startOffset + height * scanlineStride) {
            imageOutputStream.writeShort(0);
        } else {
            imageOutputStream.writeShort(8);
            imageOutputStream.writeShort((ymin - startOffset) / scanlineStride);
            imageOutputStream.writeShort(0);
            imageOutputStream.writeShort((ymax - ymin + 1 - startOffset) / scanlineStride);
            imageOutputStream.writeShort(0);
        }
        for (int j = ymin; j < ymax; j += scanlineStride) {
            int xy = j;
            int xymax = j + width;
            int skipCount = 0;
            while (xy < xymax && pixels[xy] == prevPixels[xy]) {
                ++xy;
                ++skipCount;
            }
            if (skipCount == width) {
                imageOutputStream.write(1);
                imageOutputStream.write(-1);
                continue;
            }
            imageOutputStream.write(Math.min(255, skipCount + 1));
            skipCount -= Math.min(254, skipCount);
            while (skipCount > 0) {
                imageOutputStream.write(0);
                imageOutputStream.write(Math.min(255, skipCount + 1));
                skipCount -= Math.min(254, skipCount);
            }
            int literalCount = 0;
            int repeatCount = 0;
            while (xy < xymax) {
                skipCount = 0;
                while (xy < xymax && pixels[xy] == prevPixels[xy]) {
                    ++xy;
                    ++skipCount;
                }
                int repeatedValue = pixels[xy -= skipCount];
                for (repeatCount = 0; xy < xymax && repeatCount < 127 && pixels[xy] == repeatedValue; ++xy, ++repeatCount) {
                }
                if (skipCount < 1 && (xy -= repeatCount) + skipCount < xymax && repeatCount < 2) {
                    if (++literalCount == 127) {
                        imageOutputStream.write(literalCount);
                        this.writeInts24(imageOutputStream, pixels, xy - literalCount + 1, literalCount);
                        literalCount = 0;
                    }
                } else {
                    if (literalCount > 0) {
                        imageOutputStream.write(literalCount);
                        this.writeInts24(imageOutputStream, pixels, xy - literalCount, literalCount);
                        literalCount = 0;
                    }
                    if (xy + skipCount == xymax) {
                        xy += skipCount - 1;
                    } else if (skipCount >= repeatCount) {
                        xy += skipCount - 1;
                        while (skipCount > 0) {
                            imageOutputStream.write(0);
                            imageOutputStream.write(Math.min(255, skipCount + 1));
                            skipCount -= Math.min(254, skipCount);
                        }
                    } else {
                        imageOutputStream.write(-repeatCount);
                        this.writeInt24(imageOutputStream, repeatedValue);
                        xy += repeatCount - 1;
                    }
                }
                ++xy;
            }
            if (literalCount > 0) {
                imageOutputStream.write(literalCount);
                this.writeInts24(imageOutputStream, pixels, xy - literalCount, literalCount);
                literalCount = 0;
            }
            imageOutputStream.write(-1);
        }
        long endPos = imageOutputStream.getStreamPosition();
        imageOutputStream.seek(headerPos);
        imageOutputStream.writeInt((int)(endPos - headerPos));
        imageOutputStream.seek(endPos);
    }

    private void writeKey32(ImageOutputStream imageOutputStream, int[] pixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        imageOutputStream.setByteOrder(ByteOrder.BIG_ENDIAN);
        long headerPos = imageOutputStream.getStreamPosition();
        imageOutputStream.writeInt(0);
        imageOutputStream.writeShort(0);
        int ymax = startOffset + height * scanlineStride;
        for (int j = startOffset; j < ymax; j += scanlineStride) {
            int xymax = j + width;
            imageOutputStream.write(1);
            int literalCount = 0;
            int repeatCount = 0;
            int xy;
            for (xy = j; xy < xymax; ++xy) {
                int repeatedValue = pixels[xy];
                for (repeatCount = 0; xy < xymax && repeatCount < 127 && pixels[xy] == repeatedValue; ++xy, ++repeatCount) {
                }
                xy -= repeatCount;
                if (repeatCount < 2) {
                    if (++literalCount <= 126) continue;
                    imageOutputStream.write(literalCount);
                    imageOutputStream.writeInts(pixels, xy - literalCount + 1, literalCount);
                    literalCount = 0;
                    continue;
                }
                if (literalCount > 0) {
                    imageOutputStream.write(literalCount);
                    imageOutputStream.writeInts(pixels, xy - literalCount, literalCount);
                    literalCount = 0;
                }
                imageOutputStream.write(-repeatCount);
                imageOutputStream.writeInt(repeatedValue);
                xy += repeatCount - 1;
            }
            if (literalCount > 0) {
                imageOutputStream.write(literalCount);
                imageOutputStream.writeInts(pixels, xy - literalCount, literalCount);
                literalCount = 0;
            }
            imageOutputStream.write(-1);
        }
        long endPos = imageOutputStream.getStreamPosition();
        imageOutputStream.seek(headerPos);
        imageOutputStream.writeInt((int)(endPos - headerPos));
        imageOutputStream.seek(endPos);
    }

    private void writeDelta32(ImageOutputStream imageOutputStream, int[] pixels, int[] prevPixels, int width, int height, int startOffset, int scanlineStride) throws IOException {
        imageOutputStream.setByteOrder(ByteOrder.BIG_ENDIAN);
        int ymax = startOffset + height * scanlineStride;
        int scanIndex;
        int scanEnd;
        int ymin;
        firstChangedRowScan: for (ymin = startOffset; ymin < ymax; ymin += scanlineStride) {
            scanEnd = ymin + width;
            for (scanIndex = ymin; scanIndex < scanEnd; ++scanIndex) {
                if (pixels[scanIndex] != prevPixels[scanIndex]) break firstChangedRowScan;
            }
        }
        if (ymin == ymax) {
            imageOutputStream.writeInt(4);
            return;
        }
        lastChangedRowScan: while (ymax > ymin) {
            scanEnd = ymax - scanlineStride + width;
            for (scanIndex = ymax - scanlineStride; scanIndex < scanEnd; ++scanIndex) {
                if (pixels[scanIndex] != prevPixels[scanIndex]) break lastChangedRowScan;
            }
            ymax -= scanlineStride;
        }
        long headerPos = imageOutputStream.getStreamPosition();
        imageOutputStream.writeInt(0);
        if (ymin == startOffset && ymax == startOffset + height * scanlineStride) {
            imageOutputStream.writeShort(0);
        } else {
            imageOutputStream.writeShort(8);
            imageOutputStream.writeShort((ymin - startOffset) / scanlineStride);
            imageOutputStream.writeShort(0);
            imageOutputStream.writeShort((ymax - ymin + 1 - startOffset) / scanlineStride);
            imageOutputStream.writeShort(0);
        }
        for (int j = ymin; j < ymax; j += scanlineStride) {
            int xy = j;
            int xymax = j + width;
            int skipCount = 0;
            while (xy < xymax && pixels[xy] == prevPixels[xy]) {
                ++xy;
                ++skipCount;
            }
            if (skipCount == width) {
                imageOutputStream.write(1);
                imageOutputStream.write(-1);
                continue;
            }
            imageOutputStream.write(Math.min(255, skipCount + 1));
            if (skipCount > 254) {
                skipCount -= 254;
                while (skipCount > 254) {
                    imageOutputStream.write(0);
                    imageOutputStream.write(255);
                    skipCount -= 254;
                }
                imageOutputStream.write(0);
                imageOutputStream.write(skipCount + 1);
            }
            int literalCount = 0;
            int repeatCount = 0;
            while (xy < xymax) {
                skipCount = 0;
                while (xy < xymax && pixels[xy] == prevPixels[xy]) {
                    ++xy;
                    ++skipCount;
                }
                int repeatedValue = pixels[xy -= skipCount];
                for (repeatCount = 0; xy < xymax && repeatCount < 127 && pixels[xy] == repeatedValue; ++xy, ++repeatCount) {
                }
                if (skipCount < 1 && (xy -= repeatCount) + skipCount < xymax && repeatCount < 2) {
                    if (++literalCount == 127) {
                        imageOutputStream.write(literalCount);
                        imageOutputStream.writeInts(pixels, xy - literalCount + 1, literalCount);
                        literalCount = 0;
                    }
                } else {
                    if (literalCount > 0) {
                        imageOutputStream.write(literalCount);
                        imageOutputStream.writeInts(pixels, xy - literalCount, literalCount);
                        literalCount = 0;
                    }
                    if (xy + skipCount == xymax) {
                        xy += skipCount - 1;
                    } else if (skipCount >= repeatCount) {
                        while (skipCount > 254) {
                            imageOutputStream.write(0);
                            imageOutputStream.write(255);
                            xy += 254;
                            skipCount -= 254;
                        }
                        imageOutputStream.write(0);
                        imageOutputStream.write(skipCount + 1);
                        xy += skipCount - 1;
                    } else {
                        imageOutputStream.write(-repeatCount);
                        imageOutputStream.writeInt(repeatedValue);
                        xy += repeatCount - 1;
                    }
                }
                ++xy;
            }
            if (literalCount > 0) {
                imageOutputStream.write(literalCount);
                imageOutputStream.writeInts(pixels, xy - literalCount, literalCount);
                literalCount = 0;
            }
            imageOutputStream.write(-1);
        }
        long endPos = imageOutputStream.getStreamPosition();
        imageOutputStream.seek(headerPos);
        imageOutputStream.writeInt((int)(endPos - headerPos));
        imageOutputStream.seek(endPos);
    }

}

