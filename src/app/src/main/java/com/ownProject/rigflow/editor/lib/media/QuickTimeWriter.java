package com.ownProject.rigflow.editor.lib.media;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteOrder;
import javax.imageio.stream.ImageOutputStream;

public class QuickTimeWriter extends QuickTimeOutputStream implements MovieWriter {
    private static MediaFormat quickTimeFileFormat = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.FILE, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime");
    public static final MediaFormat VIDEO_RAW = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "raw ", VideoFormatKeys.COMPRESSOR_NAME_KEY, "NONE");
    public static final MediaFormat VIDEO_ANIMATION = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "rle ", VideoFormatKeys.COMPRESSOR_NAME_KEY, "Animation");
    public static final MediaFormat VIDEO_JPEG = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "jpeg", VideoFormatKeys.COMPRESSOR_NAME_KEY, "Photo - JPEG");
    public static final MediaFormat VIDEO_PNG = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "png ", VideoFormatKeys.COMPRESSOR_NAME_KEY, "PNG");
    public static final MediaFormat VIDEO_TSCC = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "tscc", VideoFormatKeys.COMPRESSOR_NAME_KEY, "Techsmith Screen Capture");

    public QuickTimeWriter(ImageOutputStream imageOutputStream) throws IOException {
        super(imageOutputStream);
    }

    @Override
    public final MediaFormat getFormat(int trackIndex) {
        return this.tracks.get(trackIndex).mediaFormat;
    }

    @Override
    public final int addTrack(MediaFormat format) throws IOException {
        if (format.get(VideoFormatKeys.MEDIA_TYPE_KEY) == MediaType.VIDEO) {
            Rational frameRate = (Rational)format.get(VideoFormatKeys.FRAME_RATE_KEY);
            Rational sameFrameRate = (Rational)format.get(VideoFormatKeys.FRAME_RATE_KEY);
            Rational syncFrameRate = (Rational)format.get(VideoFormatKeys.FRAME_RATE_KEY);
            return this.addVideoTrack((String)format.get(VideoFormatKeys.ENCODING_KEY), (String)format.get(VideoFormatKeys.COMPRESSOR_NAME_KEY), Math.min(6000L, frameRate.numerator * sameFrameRate.denominator), (Integer)format.get(VideoFormatKeys.WIDTH_KEY), (Integer)format.get(VideoFormatKeys.HEIGHT_KEY), (Integer)format.get(VideoFormatKeys.DEPTH_KEY), (int)syncFrameRate.denominator);
        }
        if (format.get(VideoFormatKeys.MEDIA_TYPE_KEY) == MediaType.AUDIO) {
            int sampleSizeInBits = (Integer)format.getOrDefault(AudioFormatKeys.SAMPLE_SIZE_IN_BITS, 16);
            ByteOrder byteOrder = (ByteOrder)format.getOrDefault(AudioFormatKeys.BYTE_ORDER, ByteOrder.BIG_ENDIAN);
            boolean isSigned = (Boolean)format.getOrDefault(AudioFormatKeys.SIGNED, sampleSizeInBits > 8);
            String encoding = (String)format.getOrDefault(VideoFormatKeys.ENCODING_KEY, null);
            Rational audioFrameRate = (Rational)format.getOrDefault(VideoFormatKeys.FRAME_RATE_KEY, format.get(AudioFormatKeys.SAMPLE_RATE));
            int channels = (Integer)format.getOrDefault(AudioFormatKeys.CHANNELS, 1);
            int frameSize = (Integer)format.getOrDefault(AudioFormatKeys.FRAME_SIZE, (sampleSizeInBits + 7) / 8 * sampleSizeInBits);
            if (encoding == null) {
                encoding = isSigned ? (byteOrder == ByteOrder.BIG_ENDIAN ? "twos" : "sowt") : "raw ";
            }
            long timeScale = ((Rational)format.get(AudioFormatKeys.SAMPLE_RATE)).longValue();
            double sampleRate = ((Rational)format.get(AudioFormatKeys.SAMPLE_RATE)).doubleValue();
            Rational rational = (Rational)format.get(AudioFormatKeys.SAMPLE_RATE);
            return this.addAudioTrack(encoding, timeScale, sampleRate, channels, sampleSizeInBits, false, new Rational(rational.numerator * audioFrameRate.denominator, rational.denominator * audioFrameRate.numerator).intValue(), frameSize, isSigned, byteOrder);
        }
        throw new IOException("Unsupported media type:" + format.get(VideoFormatKeys.MEDIA_TYPE_KEY));
    }

    @Override
    public final void write(int trackIndex, MediaBuffer inputBuffer) throws IOException {
        this.ensureStarted();
        QuickTimeTrack track = this.tracks.get(trackIndex);
        if (track.outputBuffer == null) {
            track.outputBuffer = new MediaBuffer();
            track.outputBuffer.mediaFormat = track.mediaFormat;
        }
        MediaBuffer outputBuffer;
        if (track.mediaFormat.removeKeys(VideoFormatKeys.FRAME_RATE_KEY).matches(inputBuffer.mediaFormat)) {
            outputBuffer = inputBuffer;
        } else {
            outputBuffer = track.outputBuffer;
            boolean isKeyframe = track.syncInterval != 0 && track.sampleCount % track.syncInterval == 0L;
            inputBuffer.setFlag(CodecBufferFlag.KEYFRAME, isKeyframe);
            if (track.mediaCodec == null) {
                MediaFormat trackFormat = track.mediaFormat;
                MediaFormat codecQuery = new MediaFormat(VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime").append(trackFormat);
                CodecRegistry instance = CodecRegistry.getInstance();
                MediaCodec[] codecs = instance.getCodecs(null, codecQuery);
                track.mediaCodec = codecs.length == 0 ? null : codecs[0];
                trackFormat.get(VideoFormatKeys.ENCODING_KEY);
                if (track.mediaCodec != null) {
                    if (trackFormat.get(VideoFormatKeys.MEDIA_TYPE_KEY) == MediaType.VIDEO) {
                        track.mediaCodec.setInputFormat(new MediaFormat(VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image", VideoFormatKeys.DATA_CLASS_KEY, BufferedImage.class).append(trackFormat));
                        if (null == track.mediaCodec.setOutputFormat(new MediaFormat(VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.DATA_CLASS_KEY, byte[].class).append(trackFormat))) {
                            throw new UnsupportedOperationException("Input format not supported:" + trackFormat);
                        }
                    } else {
                        Object[] inputFormatProperties = new Object[6];
                        inputFormatProperties[0] = VideoFormatKeys.MIME_TYPE_KEY;
                        inputFormatProperties[1] = "Java";
                        inputFormatProperties[2] = VideoFormatKeys.ENCODING_KEY;
                        FormatKey formatKey = AudioFormatKeys.SIGNED;
                        inputFormatProperties[3] = trackFormat.properties.containsKey(formatKey) && (Boolean)trackFormat.get(AudioFormatKeys.SIGNED) ? AudioFormatKeys.ENCODING_PCM_SIGNED : AudioFormatKeys.ENCODING_PCM_UNSIGNED;
                        inputFormatProperties[4] = VideoFormatKeys.DATA_CLASS_KEY;
                        inputFormatProperties[5] = byte[].class;
                        track.mediaCodec.setInputFormat(new MediaFormat(inputFormatProperties).append(trackFormat));
                        if (track.mediaCodec.setOutputFormat(trackFormat) == null) {
                            throw new UnsupportedOperationException("Codec output format not supported:" + trackFormat + " codec:" + track.mediaCodec);
                        }
                        track.mediaFormat = track.mediaCodec.getOutputFormat();
                    }
                }
                if (track.mediaCodec == null) {
                    throw new UnsupportedOperationException("No codec for this format " + track.mediaFormat);
                }
            }
            track.mediaCodec.process(inputBuffer, outputBuffer);
        }
        if (outputBuffer.isFlag(CodecBufferFlag.DISCARD)) {
            return;
        }
        if (track.inputTime == null) {
            track.inputTime = new Rational(0L, 1L);
            track.writeTime = new Rational(0L, 1L);
        }
        long sampleCount = outputBuffer.sampleCount;
        Rational duration = outputBuffer.sampleDuration;
        track.inputTime = track.inputTime.add(new Rational(duration.numerator * sampleCount, duration.denominator));
        duration = track.inputTime.subtract(track.writeTime);
        duration = duration.roundToDenominator(track.mediaTimeScale);
        if (duration.compareTo(new Rational(0L, 1L)) <= 0) {
            duration = new Rational(1L, track.mediaTimeScale);
        }
        track.writeTime = track.writeTime.add(duration);
        Rational writeDuration = duration;
        Rational durationCopy = duration;
        long scaledDuration = writeDuration.numerator * (track.mediaTimeScale / durationCopy.denominator);
        this.writeSamples(trackIndex, inputBuffer.sampleCount, (byte[])outputBuffer.sampleData, outputBuffer.offset, outputBuffer.length, scaledDuration / inputBuffer.sampleCount, outputBuffer.isFlag(CodecBufferFlag.KEYFRAME));
    }
}

