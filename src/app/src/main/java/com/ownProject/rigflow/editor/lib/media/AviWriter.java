package com.ownProject.rigflow.editor.lib.media;

import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.stream.ImageOutputStream;

public class AviWriter extends AviOutputStream implements MovieWriter {
    private static MediaFormat fileFormat = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.FILE, VideoFormatKeys.MIME_TYPE_KEY, "video/avi");
    public static final MediaFormat VIDEO_RAW = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "DIB ", VideoFormatKeys.COMPRESSOR_NAME_KEY, "NONE");
    public static final MediaFormat VIDEO_JPEG = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "MJPG", VideoFormatKeys.COMPRESSOR_NAME_KEY, "NONE");
    public static final MediaFormat VIDEO_PNG = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "png ", VideoFormatKeys.COMPRESSOR_NAME_KEY, "NONE");
    public static final MediaFormat VIDEO_SCREEN_CAPTURE = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.COMPRESSOR_NAME_KEY, "NONE");

    public AviWriter(ImageOutputStream imageOutputStream) throws IOException {
        super(imageOutputStream);
    }

    @Override
    public final MediaFormat getFormat(int index) {
        return this.tracks.get(index).mediaFormat;
    }

    @Override
    public final int addTrack(MediaFormat format) throws IOException {
        if (format.get(VideoFormatKeys.MEDIA_TYPE_KEY) == MediaType.VIDEO) {
            Rational frameRate = (Rational)format.get(VideoFormatKeys.FRAME_RATE_KEY);
            return this.addVideoTrack((String)format.get(VideoFormatKeys.ENCODING_KEY), frameRate.denominator, frameRate.numerator, (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), (Integer)format.get(VideoFormatKeys.DEPTH_KEY), frameRate.roundToDenominator(1L).intValue());
        }
        AviOutputStream stream = (AviOutputStream)this;
        long timeScale = 1L;
        long sampleRate = ((Rational)format.getOrDefault(AudioFormatKeys.SAMPLE_RATE, new Rational(41000L, 0L))).longValue();
        int channelCount = (Integer)format.getOrDefault(AudioFormatKeys.CHANNELS, 1);
        int sampleSizeInBits = (Integer)format.getOrDefault(AudioFormatKeys.SAMPLE_SIZE_IN_BITS, 16);
        boolean isCompressed = false;
        int frameDuration = 1;
        int frameSize = (Integer)format.getOrDefault(AudioFormatKeys.FRAME_SIZE, (sampleSizeInBits + 7) / 8 * channelCount);
        String encoding = (String)format.get(VideoFormatKeys.ENCODING_KEY);
        int waveFormatTag;
        if (encoding == null) {
            waveFormatTag = 1;
        } else if (encoding.equals(AudioFormatKeys.ENCODING_ALAW)) {
            waveFormatTag = 1;
        } else if (encoding.equals(AudioFormatKeys.ENCODING_PCM_SIGNED)) {
            waveFormatTag = 1;
        } else if (encoding.equals(AudioFormatKeys.ENCODING_PCM_UNSIGNED)) {
            waveFormatTag = 1;
        } else if (encoding.equals(AudioFormatKeys.ENCODING_ULAW)) {
            waveFormatTag = 1;
        } else if (encoding.equals("MP3")) {
            waveFormatTag = 1;
        } else {
            String text = (String)format.get(VideoFormatKeys.ENCODING_KEY);
            byte[] encodingBytes = text.getBytes(StandardCharsets.US_ASCII);
            waveFormatTag = (encodingBytes[0] << 24 | encodingBytes[1] << 16 | encodingBytes[2] << 8 | encodingBytes[3]) & 0xFFFF;
        }
        return stream.addAudioTrack(waveFormatTag, timeScale, sampleRate, channelCount, sampleSizeInBits, isCompressed, frameDuration, frameSize);
    }

    @Override
    public final void write(int trackIndex, MediaBuffer buffer) throws IOException {
        this.ensureStarted();
        if (buffer.flags.contains(CodecBufferFlag.DISCARD)) {
            return;
        }
        AviTrack aviTrack = this.tracks.get(trackIndex);
        boolean isKeyframe = buffer.flags.contains(CodecBufferFlag.KEYFRAME);
        if (buffer.sampleData instanceof BufferedImage && aviTrack.syncInterval != 0) {
            isKeyframe = buffer.flags.contains(CodecBufferFlag.KEYFRAME) | aviTrack.samples.size() % aviTrack.syncInterval == 0;
        }
        boolean isPaletteChange = false;
        if (buffer.sampleData instanceof BufferedImage && aviTrack instanceof AviVideoTrack) {
            boolean forceKeyframe = isKeyframe;
            BufferedImage trackFormat = (BufferedImage)buffer.sampleData;
            isPaletteChange = trackFormat.getColorModel() instanceof IndexColorModel && this.writePaletteIfChanged(trackIndex, (IndexColorModel)trackFormat.getColorModel(), forceKeyframe);
        } else if (buffer.header instanceof IndexColorModel) {
            isPaletteChange = this.writePaletteIfChanged(trackIndex, (IndexColorModel)buffer.header, isKeyframe);
        }
        if (buffer.mediaFormat.removeKeys(VideoFormatKeys.FRAME_RATE_KEY).matches(aviTrack.mediaFormat) && buffer.sampleData instanceof byte[]) {
            this.writeSamples(trackIndex, buffer.sampleCount, (byte[])buffer.sampleData, buffer.offset, buffer.length, buffer.isFlag(CodecBufferFlag.KEYFRAME) && !isPaletteChange);
            return;
        }
        if (aviTrack.mediaCodec == null) {
            MediaFormat requestedFormat = aviTrack.mediaFormat;
            MediaFormat mediaFormat = new MediaFormat(VideoFormatKeys.MIME_TYPE_KEY, "video/avi").append(requestedFormat);
            CodecRegistry instance = CodecRegistry.getInstance();
            MediaCodec[] codecs = instance.getCodecs(null, mediaFormat);
            aviTrack.mediaCodec = codecs.length == 0 ? null : codecs[0];
            requestedFormat.get(VideoFormatKeys.ENCODING_KEY);
            if (aviTrack.mediaCodec != null) {
                if (requestedFormat.get(VideoFormatKeys.MEDIA_TYPE_KEY) == MediaType.VIDEO) {
                    aviTrack.mediaCodec.setInputFormat(new MediaFormat(VideoFormatKeys.ENCODING_KEY, "image", VideoFormatKeys.DATA_CLASS_KEY, BufferedImage.class).append(requestedFormat));
                    if (null == aviTrack.mediaCodec.setOutputFormat(new MediaFormat(VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE).append(requestedFormat))) {
                        throw new UnsupportedOperationException("Track " + aviTrack + " codec does not support format " + requestedFormat + ". codec=" + aviTrack.mediaCodec);
                    }
                } else {
                    aviTrack.mediaCodec.setInputFormat(null);
                    if (null == aviTrack.mediaCodec.setOutputFormat(requestedFormat)) {
                        throw new UnsupportedOperationException("Track " + aviTrack + " codec " + aviTrack.mediaCodec + " does not support format. " + requestedFormat);
                    }
                }
            }
            if (aviTrack.mediaCodec == null) {
                throw new UnsupportedOperationException("No codec for this format " + aviTrack.mediaFormat + "(" + AviWriter.typeToInt((String)aviTrack.mediaFormat.get(VideoFormatKeys.ENCODING_KEY)) + ")");
            }
        }
        if (aviTrack.outputBuffer == null) {
            aviTrack.outputBuffer = new MediaBuffer();
        }
        MediaBuffer outputBuffer = aviTrack.outputBuffer;
        if (aviTrack.mediaCodec.process(buffer, outputBuffer) != 0) {
            throw new IOException("Codec failed or could not encode the sample in a single step.");
        }
        if (outputBuffer.isFlag(CodecBufferFlag.DISCARD)) {
            return;
        }
        this.writeSamples(trackIndex, outputBuffer.sampleCount, (byte[])outputBuffer.sampleData, outputBuffer.offset, outputBuffer.length, isKeyframe && !isPaletteChange);
    }

    private boolean writePaletteIfChanged(int trackIndex, IndexColorModel imagePalette, boolean isKeyframe) throws IOException {
        this.ensureStarted();
        AviVideoTrack aviVideoTrack = (AviVideoTrack)this.tracks.get(trackIndex);
        int bitCount = aviVideoTrack.bitCount;
        ByteArrayImageOutputStream paletteBuffer = null;
        boolean isPaletteChange = false;
        switch (bitCount) {
            case 4:
                int[] newNibbleRgbs = new int[16];
                imagePalette.getRGBs(newNibbleRgbs);
                int[] oldNibbleRgbs = new int[16];
                if (aviVideoTrack.previousPalette == null) {
                    aviVideoTrack.previousPalette = aviVideoTrack.palette;
                }
                aviVideoTrack.previousPalette.getRGBs(oldNibbleRgbs);
                if (!isKeyframe && Arrays.equals(newNibbleRgbs, oldNibbleRgbs)) break;
                isPaletteChange = true;
                aviVideoTrack.previousPalette = imagePalette;
                int firstIndex = 0;
                int lastIndex = imagePalette.getMapSize() - 1;
                paletteBuffer = new ByteArrayImageOutputStream(ByteOrder.LITTLE_ENDIAN);
                paletteBuffer.writeByte(firstIndex);
                paletteBuffer.writeByte(lastIndex - firstIndex + 1);
                paletteBuffer.writeShort(0);
                while (firstIndex <= lastIndex) {
                    paletteBuffer.writeByte(newNibbleRgbs[firstIndex] >>> 16 & 0xFF);
                    paletteBuffer.writeByte(newNibbleRgbs[firstIndex] >>> 8 & 0xFF);
                    paletteBuffer.writeByte(newNibbleRgbs[firstIndex] & 0xFF);
                    paletteBuffer.writeByte(0);
                    ++firstIndex;
                }
                break;
            case 8:
                int[] newByteRgbs = new int[256];
                imagePalette.getRGBs(newByteRgbs);
                int[] oldByteRgbs = new int[256];
                if (aviVideoTrack.previousPalette != null) {
                    aviVideoTrack.previousPalette.getRGBs(oldByteRgbs);
                }
                if (!isKeyframe && Arrays.equals(newByteRgbs, oldByteRgbs)) break;
                isPaletteChange = true;
                aviVideoTrack.previousPalette = imagePalette;
                int firstEntry = 0;
                int lastEntry = imagePalette.getMapSize() - 1;
                paletteBuffer = new ByteArrayImageOutputStream(ByteOrder.LITTLE_ENDIAN);
                paletteBuffer.writeByte(firstEntry);
                paletteBuffer.writeByte(lastEntry - firstEntry + 1);
                paletteBuffer.writeShort(0);
                while (firstEntry <= lastEntry) {
                    paletteBuffer.writeByte(newByteRgbs[firstEntry] >>> 16 & 0xFF);
                    paletteBuffer.writeByte(newByteRgbs[firstEntry] >>> 8 & 0xFF);
                    paletteBuffer.writeByte(newByteRgbs[firstEntry] & 0xFF);
                    paletteBuffer.writeByte(0);
                    ++firstEntry;
                }
                break;
        }
        if (paletteBuffer != null) {
            paletteBuffer.close();
            this.writePalette(trackIndex, paletteBuffer.toByteArray(), 0, (int)paletteBuffer.length(), isKeyframe);
        }
        return isPaletteChange;
    }
}

