package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteOrder;
import java.util.zip.DeflaterOutputStream;

public class TechSmithCodec extends AbstractVideoCodec {
    private Core codecCore;
    private Object previousPixels;
    private int frameCounter;
    private DibCodecBufByteArrayOutputStream byteBuf;

    public TechSmithCodec() {
        super(new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image", VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 8), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 16), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 24)}, new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image", VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 8), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 16), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.DEPTH_KEY, 24)});
        this.name = "TechSmith Screen Capture";
    }

    @Override
    public final int process(MediaBuffer in, MediaBuffer out) {
        if (this.codecCore == null) {
            this.codecCore = new Core();
        }
        return this.encode(in, out);
    }

    private int encode(MediaBuffer in, MediaBuffer out) {
        out.setMetaTo(in);
        out.mediaFormat = this.outputFormat;
        if (in.isFlag(CodecBufferFlag.DISCARD)) {
            return 0;
        }
        DibCodecBufByteArrayOutputStream tmpOut;
        if (out.sampleData instanceof byte[]) {
            tmpOut = new DibCodecBufByteArrayOutputStream((byte[])out.sampleData);
        } else {
            if (this.byteBuf == null) {
                this.byteBuf = new DibCodecBufByteArrayOutputStream(4096);
            }
            tmpOut = this.byteBuf;
            tmpOut.reset();
        }
        boolean isKeyframe = this.frameCounter == 0 || this.frameCounter % (Integer)this.outputFormat.getOrDefault(VideoFormatKeys.KEY_FRAME_INTERVAL_KEY, ((Rational)this.outputFormat.get(VideoFormatKeys.FRAME_RATE_KEY)).intValue()) == 0;
        out.setFlag(CodecBufferFlag.KEYFRAME, isKeyframe);
        out.setFlag(CodecBufferFlag.SAME_DATA, false);
        ++this.frameCounter;
        MediaFormat format = this.outputFormat;
        Rectangle rectangle;
        int scanlineStride;
        if (in.sampleData instanceof BufferedImage) {
            BufferedImage bufferedImage = (BufferedImage)in.sampleData;
            WritableRaster pixelBuffer = bufferedImage.getRaster();
            scanlineStride = pixelBuffer.getSampleModel().getWidth();
            rectangle = pixelBuffer.getBounds();
            rectangle.x -= pixelBuffer.getSampleModelTranslateX();
            rectangle.y -= pixelBuffer.getSampleModelTranslateY();
            out.header = bufferedImage.getColorModel();
        } else {
            rectangle = new Rectangle(0, 0, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY));
            scanlineStride = (Integer)format.get(VideoFormatKeys.WIDTH_KEY);
            out.header = null;
        }
        int offset = rectangle.x + rectangle.y * scanlineStride;
        try {
            switch ((Integer)format.get(VideoFormatKeys.DEPTH_KEY)) {
                case 8:
                    byte[] pixels8 = this.getIndexed8(in);
                    if (pixels8 == null) {
                        out.setFlag(CodecBufferFlag.DISCARD, true);
                        return 0;
                    }
                    if (isKeyframe) {
                        this.codecCore.encodeKey8(tmpOut, pixels8, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), offset, scanlineStride);
                    } else {
                        if (in.isFlag(CodecBufferFlag.SAME_DATA)) {
                            Core core = this.codecCore;
                            core.out.clear();
                            core.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
                            core.out.write(0);
                            core.out.write(1);
                            DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(tmpOut);
                            core.out.toOutputStream(deflaterOutputStream);
                            deflaterOutputStream.finish();
                        } else {
                            this.codecCore.encodeDelta8(tmpOut, pixels8, (byte[])this.previousPixels, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), offset, scanlineStride);
                        }
                        out.setFlag(CodecBufferFlag.KEYFRAME, false);
                    }
                    if (this.previousPixels == null) {
                        this.previousPixels = pixels8.clone();
                        break;
                    }
                    EditorGlobals.arrayCopy(pixels8, 0, (byte[])this.previousPixels, 0, pixels8.length);
                    break;
                case 16:
                    short[] pixels16 = this.getRgb15(in);
                    if (pixels16 == null) {
                        out.setFlag(CodecBufferFlag.DISCARD, true);
                        return 0;
                    }
                    if (isKeyframe) {
                        this.codecCore.encodeKey16(tmpOut, pixels16, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), offset, scanlineStride);
                    } else if (in.isFlag(CodecBufferFlag.SAME_DATA)) {
                        Core core = this.codecCore;
                        core.out.clear();
                        core.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
                        core.out.write(0);
                        core.out.write(1);
                        DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(tmpOut);
                        core.out.toOutputStream(deflaterOutputStream);
                        deflaterOutputStream.finish();
                    } else {
                        this.codecCore.encodeDelta16(tmpOut, pixels16, (short[])this.previousPixels, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), offset, scanlineStride);
                    }
                    if (this.previousPixels == null) {
                        this.previousPixels = pixels16.clone();
                        break;
                    }
                    EditorGlobals.arrayCopy(pixels16, 0, (short[])this.previousPixels, 0, pixels16.length);
                    break;
                case 24:
                    int[] pixels24 = this.getRgb24(in);
                    if (pixels24 == null) {
                        out.setFlag(CodecBufferFlag.DISCARD, true);
                        return 0;
                    }
                    if (isKeyframe) {
                        this.codecCore.encodeKey24(tmpOut, pixels24, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), offset, scanlineStride);
                        out.setFlag(CodecBufferFlag.KEYFRAME, true);
                    } else {
                        if (in.isFlag(CodecBufferFlag.SAME_DATA)) {
                            Core core = this.codecCore;
                            core.out.clear();
                            core.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
                            core.out.write(0);
                            core.out.write(1);
                            DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(tmpOut);
                            core.out.toOutputStream(deflaterOutputStream);
                            deflaterOutputStream.finish();
                        } else {
                            this.codecCore.encodeDelta24(tmpOut, pixels24, (int[])this.previousPixels, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), offset, scanlineStride);
                        }
                        out.setFlag(CodecBufferFlag.KEYFRAME, false);
                    }
                    if (this.previousPixels == null) {
                        this.previousPixels = pixels24.clone();
                        break;
                    }
                    EditorGlobals.arrayCopy(pixels24, 0, (int[])this.previousPixels, 0, pixels24.length);
                    break;
                default:
                    out.setFlag(CodecBufferFlag.DISCARD, true);
                    return 1;
            }
            out.mediaFormat = this.outputFormat;
            out.sampleData = tmpOut.getBuf();
            out.offset = 0;
            out.sampleCount = 1;
            out.length = tmpOut.size();
            return 0;
        }
        catch (IOException e) {
            EditorGlobals.logWarning("TechSmith codec failed: ", e);
            out.setFlag(CodecBufferFlag.DISCARD, true);
            return 0;
        }
    }

    public static final class Core extends AbstractVideoCodecCore {
        ByteArrayImageOutputStream out = new ByteArrayImageOutputStream(ByteOrder.LITTLE_ENDIAN);

        public void encodeDelta8(OutputStream outputStream, byte[] data, byte[] prev, int width, int height, int offset, int scanlineStride) throws IOException {
            this.out.clear();
            this.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
            int ymax = offset + height * scanlineStride;
            int upsideDown = ymax - scanlineStride + offset;
            int verticalSkip = 0;
            while (offset < ymax) {
                int xy = upsideDown - offset;
                int xymax = xy + width;
                int skipCount = 0;
                while (xy < xymax && data[xy] == prev[xy]) {
                    ++xy;
                    ++skipCount;
                }
                if (skipCount == width) {
                    ++verticalSkip;
                } else {
                    while (verticalSkip > 0 || skipCount > 0) {
                        this.out.write(0);
                        this.out.write(2);
                        this.out.write(Math.min(255, skipCount));
                        this.out.write(Math.min(255, verticalSkip));
                        skipCount -= Math.min(255, skipCount);
                        verticalSkip -= Math.min(255, verticalSkip);
                    }
                    int literalCount = 0;
                    int repeatCount = 0;
                    int pixelVal;
                    while (xy < xymax) {
                        skipCount = 0;
                        while (xy < xymax && data[xy] == prev[xy]) {
                            ++xy;
                            ++skipCount;
                        }
                        pixelVal = data[xy -= skipCount];
                        for (repeatCount = 0; xy < xymax && repeatCount < 255 && data[xy] == pixelVal; ++xy, ++repeatCount) {
                        }
                        if (skipCount < 4 && (xy -= repeatCount) + skipCount < xymax && repeatCount < 3) {
                            ++literalCount;
                        } else {
                            while (literalCount > 0) {
                                if (literalCount < 3) {
                                    this.out.write(1);
                                    this.out.write(data[xy - literalCount]);
                                    --literalCount;
                                    continue;
                                }
                                int chunkLen = Math.min(254, literalCount);
                                this.out.write(0);
                                this.out.write(chunkLen);
                                this.out.write(data, xy - literalCount, chunkLen);
                                if ((chunkLen & 1) == 1) {
                                    this.out.write(0);
                                }
                                literalCount -= chunkLen;
                            }
                            if (xy + skipCount == xymax) {
                                xy += skipCount - 1;
                            } else if (skipCount >= repeatCount) {
                                while (skipCount > 0) {
                                    this.out.write(0);
                                    this.out.write(2);
                                    this.out.write(Math.min(255, skipCount));
                                    this.out.write(0);
                                    xy += Math.min(255, skipCount);
                                    skipCount -= Math.min(255, skipCount);
                                }
                                --xy;
                            } else {
                                this.out.write(repeatCount);
                                this.out.write(pixelVal);
                                xy += repeatCount - 1;
                            }
                        }
                        ++xy;
                    }
                    while (literalCount > 0) {
                        if (literalCount < 3) {
                            this.out.write(1);
                            this.out.write(data[xy - literalCount]);
                            --literalCount;
                            continue;
                        }
                        pixelVal = Math.min(254, literalCount);
                        this.out.write(0);
                        this.out.write(pixelVal);
                        this.out.write(data, xy - literalCount, pixelVal);
                        if ((pixelVal & 1) == 1) {
                            this.out.write(0);
                        }
                        literalCount -= pixelVal;
                    }
                    this.out.write(0);
                    this.out.write(0);
                }
                offset += scanlineStride;
            }
            this.out.write(0);
            this.out.write(1);
            if (this.out.length() == 2L) {
                this.out.toOutputStream(outputStream);
            } else {
                DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream);
                this.out.toOutputStream(deflaterOutputStream);
                deflaterOutputStream.finish();
            }
        }

        public void encodeKey8(OutputStream outputStream, byte[] data, int width, int height, int offset, int scanlineStride) throws IOException {
            this.out.clear();
            this.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
            int ymax = offset + height * scanlineStride;
            int upsideDown = ymax - scanlineStride + offset;
            while (offset < ymax) {
                int xy = 0;
                int xymax = xy + width;
                int literalCount = 0;
                int repeatCount = 0;
                for (xy = upsideDown - offset; xy < xymax; ++xy) {
                    byte pixelVal = data[xy];
                    for (repeatCount = 0; xy < xymax && repeatCount < 255 && data[xy] == pixelVal; ++xy, ++repeatCount) {
                    }
                    xy -= repeatCount;
                    if (repeatCount < 3) {
                        if (++literalCount != 254) continue;
                        this.out.write(0);
                        this.out.write(literalCount);
                        this.out.write(data, xy - literalCount + 1, literalCount);
                        literalCount = 0;
                        continue;
                    }
                    if (literalCount > 0) {
                        if (literalCount < 3) {
                            while (literalCount > 0) {
                                this.out.write(1);
                                this.out.write(data[xy - literalCount]);
                                --literalCount;
                            }
                        } else {
                            this.out.write(0);
                            this.out.write(literalCount);
                            this.out.write(data, xy - literalCount, literalCount);
                            if ((literalCount & 1) == 1) {
                                this.out.write(0);
                            }
                            literalCount = 0;
                        }
                    }
                    this.out.write(repeatCount);
                    this.out.write(pixelVal);
                    xy += repeatCount - 1;
                }
                if (literalCount > 0) {
                    if (literalCount < 3) {
                        while (literalCount > 0) {
                            this.out.write(1);
                            this.out.write(data[xy - literalCount]);
                            --literalCount;
                        }
                    } else {
                        this.out.write(0);
                        this.out.write(literalCount);
                        this.out.write(data, xy - literalCount, literalCount);
                        if ((literalCount & 1) == 1) {
                            this.out.write(0);
                        }
                    }
                    literalCount = 0;
                }
                this.out.write(0);
                this.out.write(0);
                offset += scanlineStride;
            }
            this.out.write(0);
            this.out.write(1);
            DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream);
            this.out.toOutputStream(deflaterOutputStream);
            deflaterOutputStream.finish();
        }

        public void encodeDelta16(OutputStream outputStream, short[] data, short[] prev, int width, int height, int offset, int scanlineStride) throws IOException {
            this.out.clear();
            this.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
            int ymax = offset + height * scanlineStride;
            int upsideDown = ymax - scanlineStride + offset;
            int verticalSkip = 0;
            while (offset < ymax) {
                int xy = upsideDown - offset;
                int xymax = xy + width;
                int skipCount = 0;
                while (xy < xymax && data[xy] == prev[xy]) {
                    ++xy;
                    ++skipCount;
                }
                if (skipCount == width) {
                    ++verticalSkip;
                } else {
                    while (verticalSkip > 0 || skipCount > 0) {
                        this.out.write(0);
                        this.out.write(2);
                        this.out.write(Math.min(255, skipCount));
                        this.out.write(Math.min(255, verticalSkip));
                        skipCount -= Math.min(255, skipCount);
                        verticalSkip -= Math.min(255, verticalSkip);
                    }
                    int literalCount = 0;
                    int repeatCount = 0;
                    int pixelVal;
                    while (xy < xymax) {
                        skipCount = 0;
                        while (xy < xymax && data[xy] == prev[xy]) {
                            ++xy;
                            ++skipCount;
                        }
                        pixelVal = data[xy -= skipCount];
                        for (repeatCount = 0; xy < xymax && repeatCount < 255 && data[xy] == pixelVal; ++xy, ++repeatCount) {
                        }
                        if (skipCount < 4 && (xy -= repeatCount) + skipCount < xymax && repeatCount < 3) {
                            ++literalCount;
                        } else {
                            while (literalCount > 0) {
                                if (literalCount < 3) {
                                    this.out.write(1);
                                    this.out.writeShort(data[xy - literalCount]);
                                    --literalCount;
                                    continue;
                                }
                                int chunkLen = Math.min(254, literalCount);
                                this.out.write(0);
                                this.out.write(chunkLen);
                                this.out.writeShorts(data, xy - literalCount, chunkLen);
                                literalCount -= chunkLen;
                            }
                            if (xy + skipCount == xymax) {
                                xy += skipCount - 1;
                            } else if (skipCount >= repeatCount) {
                                while (skipCount > 0) {
                                    this.out.write(0);
                                    this.out.write(2);
                                    this.out.write(Math.min(255, skipCount));
                                    this.out.write(0);
                                    xy += Math.min(255, skipCount);
                                    skipCount -= Math.min(255, skipCount);
                                }
                                --xy;
                            } else {
                                this.out.write(repeatCount);
                                this.out.writeShort(pixelVal);
                                xy += repeatCount - 1;
                            }
                        }
                        ++xy;
                    }
                    while (literalCount > 0) {
                        if (literalCount < 3) {
                            this.out.write(1);
                            this.out.writeShort(data[xy - literalCount]);
                            --literalCount;
                            continue;
                        }
                        pixelVal = Math.min(254, literalCount);
                        this.out.write(0);
                        this.out.write(pixelVal);
                        this.out.writeShorts(data, xy - literalCount, pixelVal);
                        literalCount -= pixelVal;
                    }
                    this.out.write(0);
                    this.out.write(0);
                }
                offset += scanlineStride;
            }
            this.out.write(0);
            this.out.write(1);
            if (this.out.length() == 2L) {
                this.out.toOutputStream(outputStream);
            } else {
                DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream);
                this.out.toOutputStream(deflaterOutputStream);
                deflaterOutputStream.finish();
            }
        }

        public void encodeKey24(OutputStream outputStream, int[] data, int width, int height, int offset, int scanlineStride) throws IOException {
            this.out.clear();
            this.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
            int ymax = offset + height * scanlineStride;
            int upsideDown = ymax - scanlineStride + offset;
            while (offset < ymax) {
                int xy = 0;
                int xymax = xy + width;
                int literalCount = 0;
                int repeatCount = 0;
                for (xy = upsideDown - offset; xy < xymax; ++xy) {
                    int pixelVal = data[xy];
                    for (repeatCount = 0; xy < xymax && repeatCount < 255 && data[xy] == pixelVal; ++xy, ++repeatCount) {
                    }
                    xy -= repeatCount;
                    if (repeatCount < 3) {
                        if (++literalCount != 254) continue;
                        this.out.write(0);
                        this.out.write(literalCount);
                        this.writeInts24LE(this.out, data, xy - literalCount + 1, literalCount);
                        literalCount = 0;
                        continue;
                    }
                    if (literalCount > 0) {
                        if (literalCount < 3) {
                            while (literalCount > 0) {
                                this.out.write(1);
                                this.writeInt24LE(this.out, data[xy - literalCount]);
                                --literalCount;
                            }
                        } else {
                            this.out.write(0);
                            this.out.write(literalCount);
                            this.writeInts24LE(this.out, data, xy - literalCount, literalCount);
                            literalCount = 0;
                        }
                    }
                    this.out.write(repeatCount);
                    this.writeInt24LE(this.out, pixelVal);
                    xy += repeatCount - 1;
                }
                if (literalCount > 0) {
                    if (literalCount < 3) {
                        while (literalCount > 0) {
                            this.out.write(1);
                            this.writeInt24LE(this.out, data[xy - literalCount]);
                            --literalCount;
                        }
                    } else {
                        this.out.write(0);
                        this.out.write(literalCount);
                        this.writeInts24LE(this.out, data, xy - literalCount, literalCount);
                    }
                    literalCount = 0;
                }
                this.out.write(0);
                this.out.write(0);
                offset += scanlineStride;
            }
            this.out.write(0);
            this.out.write(1);
            DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream);
            this.out.toOutputStream(deflaterOutputStream);
            deflaterOutputStream.finish();
        }

        public void encodeDelta24(OutputStream outputStream, int[] data, int[] prev, int width, int height, int offset, int scanlineStride) throws IOException {
            this.out.clear();
            this.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
            int ymax = offset + height * scanlineStride;
            int upsideDown = ymax - scanlineStride + offset;
            int verticalSkip = 0;
            while (offset < ymax) {
                int xy = upsideDown - offset;
                int xymax = xy + width;
                int skipCount = 0;
                while (xy < xymax && data[xy] == prev[xy]) {
                    ++xy;
                    ++skipCount;
                }
                if (skipCount == width) {
                    ++verticalSkip;
                } else {
                    while (verticalSkip > 0 || skipCount > 0) {
                        this.out.write(0);
                        this.out.write(2);
                        this.out.write(Math.min(255, skipCount));
                        this.out.write(Math.min(255, verticalSkip));
                        skipCount -= Math.min(255, skipCount);
                        verticalSkip -= Math.min(255, verticalSkip);
                    }
                    int literalCount = 0;
                    int repeatCount = 0;
                    int pixelVal;
                    while (xy < xymax) {
                        skipCount = 0;
                        while (xy < xymax && data[xy] == prev[xy]) {
                            ++xy;
                            ++skipCount;
                        }
                        pixelVal = data[xy -= skipCount];
                        for (repeatCount = 0; xy < xymax && repeatCount < 255 && data[xy] == pixelVal; ++xy, ++repeatCount) {
                        }
                        if (skipCount < 4 && (xy -= repeatCount) + skipCount < xymax && repeatCount < 3) {
                            ++literalCount;
                        } else {
                            while (literalCount > 0) {
                                if (literalCount < 3) {
                                    this.out.write(1);
                                    this.writeInt24LE(this.out, data[xy - literalCount]);
                                    --literalCount;
                                    continue;
                                }
                                int chunkLen = Math.min(254, literalCount);
                                this.out.write(0);
                                this.out.write(chunkLen);
                                this.writeInts24LE(this.out, data, xy - literalCount, chunkLen);
                                literalCount -= chunkLen;
                            }
                            if (xy + skipCount == xymax) {
                                xy += skipCount - 1;
                            } else if (skipCount >= repeatCount) {
                                while (skipCount > 0) {
                                    this.out.write(0);
                                    this.out.write(2);
                                    this.out.write(Math.min(255, skipCount));
                                    this.out.write(0);
                                    xy += Math.min(255, skipCount);
                                    skipCount -= Math.min(255, skipCount);
                                }
                                --xy;
                            } else {
                                this.out.write(repeatCount);
                                this.writeInt24LE(this.out, pixelVal);
                                xy += repeatCount - 1;
                            }
                        }
                        ++xy;
                    }
                    while (literalCount > 0) {
                        if (literalCount < 3) {
                            this.out.write(1);
                            this.writeInt24LE(this.out, data[xy - literalCount]);
                            --literalCount;
                            continue;
                        }
                        pixelVal = Math.min(254, literalCount);
                        this.out.write(0);
                        this.out.write(pixelVal);
                        this.writeInts24LE(this.out, data, xy - literalCount, pixelVal);
                        literalCount -= pixelVal;
                    }
                    this.out.write(0);
                    this.out.write(0);
                }
                offset += scanlineStride;
            }
            this.out.write(0);
            this.out.write(1);
            if (this.out.length() == 2L) {
                this.out.toOutputStream(outputStream);
            } else {
                DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream);
                this.out.toOutputStream(deflaterOutputStream);
                deflaterOutputStream.finish();
            }
        }

        public void encodeKey16(OutputStream outputStream, short[] data, int width, int height, int offset, int scanlineStride) throws IOException {
            this.out.clear();
            this.out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
            int ymax = offset + height * scanlineStride;
            int upsideDown = ymax - scanlineStride + offset;
            while (offset < ymax) {
                int xy = 0;
                int xymax = xy + width;
                int literalCount = 0;
                int repeatCount = 0;
                for (xy = upsideDown - offset; xy < xymax; ++xy) {
                    short pixelVal = data[xy];
                    for (repeatCount = 0; xy < xymax && repeatCount < 255 && data[xy] == pixelVal; ++xy, ++repeatCount) {
                    }
                    xy -= repeatCount;
                    if (repeatCount < 3) {
                        if (++literalCount != 254) continue;
                        this.out.write(0);
                        this.out.write(literalCount);
                        this.out.writeShorts(data, xy - literalCount + 1, literalCount);
                        literalCount = 0;
                        continue;
                    }
                    if (literalCount > 0) {
                        if (literalCount < 3) {
                            while (literalCount > 0) {
                                this.out.write(1);
                                this.out.writeShort(data[xy - literalCount]);
                                --literalCount;
                            }
                        } else {
                            this.out.write(0);
                            this.out.write(literalCount);
                            this.out.writeShorts(data, xy - literalCount, literalCount);
                            literalCount = 0;
                        }
                    }
                    this.out.write(repeatCount);
                    this.out.writeShort(pixelVal);
                    xy += repeatCount - 1;
                }
                if (literalCount > 0) {
                    if (literalCount < 3) {
                        while (literalCount > 0) {
                            this.out.write(1);
                            this.out.writeShort(data[xy - literalCount]);
                            --literalCount;
                        }
                    } else {
                        this.out.write(0);
                        this.out.write(literalCount);
                        this.out.writeShorts(data, xy - literalCount, literalCount);
                    }
                    literalCount = 0;
                }
                this.out.write(0);
                this.out.write(0);
                offset += scanlineStride;
            }
            this.out.write(0);
            this.out.write(1);
            DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream);
            this.out.toOutputStream(deflaterOutputStream);
            deflaterOutputStream.finish();
        }
    }
}
