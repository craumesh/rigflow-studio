package com.ownProject.rigflow.editor.lib.media;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteOrder;
import java.util.Date;
import javax.imageio.stream.ImageOutputStream;

public class QuickTimeOutputStream extends QuickTimeStreamBase implements Closeable {
    public QuickTimeOutputStream(ImageOutputStream imageOutputStream) throws IOException {
        this.imageOutputStream = imageOutputStream;
        this.streamOffset = imageOutputStream.getStreamPosition();
    }

    private long getMovieDuration() {
        long duration = 0L;
        for (QuickTimeTrack quickTimeTrack : this.tracks) {
            duration = Math.max(duration, quickTimeTrack.getTrackDuration(this.movieTimeScale));
        }
        return duration;
    }

    public final int addVideoTrack(String compressionType, String compressorName, long timeScale, int frameWidth, int frameHeight, int depth, int syncInterval) throws IOException {
        this.ensureStarted();
        if (compressionType == null || compressionType.length() != 4) {
            throw new IllegalArgumentException("compressionType must be 4 characters long:" + compressionType);
        }
        if (compressorName == null || compressorName.length() < 1 || compressorName.length() > 32) {
            throw new IllegalArgumentException("compressorName must be between 1 and 32 characters long:" + (compressorName == null ? "null" : "\"" + compressorName + "\""));
        }
        if (timeScale < 1L || timeScale > 0x200000000L) {
            throw new IllegalArgumentException("timeScale must be between 1 and 2^32:" + timeScale);
        }
        if (frameWidth < 1 || frameHeight < 1) {
            throw new IllegalArgumentException("Width and height must be greater than 0, width:" + frameWidth + " height:" + frameHeight);
        }
        QuickTimeOutputStreamWrite videoTrack = new QuickTimeOutputStreamWrite(this);
        videoTrack.mediaCompressionType = compressionType;
        videoTrack.mediaCompressorName = compressorName;
        videoTrack.mediaTimeScale = (int)timeScale;
        videoTrack.videoWidth = frameWidth;
        videoTrack.videoHeight = frameHeight;
        videoTrack.videoDepth = depth;
        videoTrack.syncInterval = syncInterval;
        videoTrack.mediaFormat = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, compressionType, VideoFormatKeys.COMPRESSOR_NAME_KEY, compressorName, VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.WIDTH_KEY, frameWidth, VideoFormatKeys.HEIGHT_KEY, frameHeight, VideoFormatKeys.DEPTH_KEY, depth, VideoFormatKeys.FRAME_RATE_KEY, new Rational(timeScale, 1L));
        this.tracks.add(videoTrack);
        return this.tracks.size() - 1;
    }

    public final int addAudioTrack(String compressionType, long timeScale, double sampleRate, int numberOfChannels, int sampleSizeInBits, boolean isCompressed, int frameDuration, int frameSize, boolean isSigned, ByteOrder byteOrder) throws IOException {
        this.ensureStarted();
        if (compressionType == null || compressionType.length() != 4) {
            throw new IllegalArgumentException("audioFormat must be 4 characters long:" + compressionType);
        }
        if (timeScale < 1L || timeScale > 0x200000000L) {
            throw new IllegalArgumentException("timeScale must be between 1 and 2^32:" + timeScale);
        }
        if (timeScale != ((int)Math.floor(sampleRate))) {
            throw new IllegalArgumentException("timeScale: " + timeScale + " must match integer portion of sampleRate: " + sampleRate);
        }
        if (numberOfChannels != 1 && numberOfChannels != 2) {
            throw new IllegalArgumentException("numberOfChannels must be 1 or 2: " + numberOfChannels);
        }
        if (sampleSizeInBits != 8 && sampleSizeInBits != 16) {
            throw new IllegalArgumentException("sampleSize must be 8 or 16: " + sampleSizeInBits);
        }
        QuickTimeAudioTrack audioTrack = new QuickTimeAudioTrack(this);
        audioTrack.mediaCompressionType = compressionType;
        audioTrack.mediaTimeScale = (int)timeScale;
        audioTrack.soundSampleRate = sampleRate;
        audioTrack.soundCompressionId = isCompressed ? -2 : -1;
        audioTrack.soundNumberOfChannels = numberOfChannels;
        audioTrack.soundSampleSize = sampleSizeInBits;
        audioTrack.soundSamplesPerPacket = frameDuration;
        if (isCompressed) {
            audioTrack.soundBytesPerPacket = frameSize;
            audioTrack.soundBytesPerFrame = frameSize * numberOfChannels;
        } else {
            audioTrack.soundBytesPerPacket = frameSize / numberOfChannels;
            audioTrack.soundBytesPerFrame = frameSize;
        }
        audioTrack.soundBytesPerSample = sampleSizeInBits / 8;
        audioTrack.mediaFormat = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.AUDIO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, compressionType, AudioFormatKeys.SAMPLE_RATE, Rational.valueOf(sampleRate), AudioFormatKeys.SAMPLE_SIZE_IN_BITS, sampleSizeInBits, AudioFormatKeys.CHANNELS, numberOfChannels, AudioFormatKeys.FRAME_SIZE, frameSize, AudioFormatKeys.SAMPLE_RATE, Rational.valueOf(sampleRate), AudioFormatKeys.SIGNED, isSigned, AudioFormatKeys.BYTE_ORDER, byteOrder);
        this.tracks.add(audioTrack);
        return this.tracks.size() - 1;
    }

    protected final void ensureStarted() throws IOException {
        this.ensureOpen();
        if (this.state == QuickTimeStreamStates.FINISHED) {
            throw new IOException("Can not write into finished movie.");
        }
        if (this.state != QuickTimeStreamStates.STARTED) {
            this.creationTime = new Date();
            this.writeProlog();
            this.mdatAtom = new QuickTimeCompositeAtom(this, "mdat");
            this.state = QuickTimeStreamStates.STARTED;
        }
    }

    public final void writeSamples(int trackIndex, int sampleCount, byte[] data, int dataOffset, int dataLength, long sampleDuration, boolean isSync) throws IOException {
        this.ensureStarted();
        if (sampleDuration <= 0L) {
            throw new IllegalArgumentException("sampleDuration must be greater 0, sampleDuration=" + sampleDuration);
        }
        if (sampleCount <= 0) {
            throw new IllegalArgumentException("sampleCount must be greater 0, sampleCount=" + sampleCount);
        }
        if (dataLength % sampleCount != 0) {
            throw new IllegalArgumentException("len must be divisable by sampleCount len=" + dataLength + " sampleCount=" + sampleCount);
        }
        QuickTimeTrack track = this.tracks.get(trackIndex);
        this.ensureOpen();
        this.ensureStarted();
        long chunkOffset = this.getRelativeStreamPosition();
        QuickTimeCompositeAtomWriteFilterOutputStream mdatOut = this.mdatAtom.getOutputStream();
        mdatOut.write(data, dataOffset, dataLength);
        int sampleLength = dataLength / sampleCount;
        QuickTimeSample firstSample = new QuickTimeSample(sampleDuration, chunkOffset, sampleLength);
        QuickTimeSample lastSample = new QuickTimeSample(sampleDuration, chunkOffset + (sampleLength * (sampleCount - 1)), sampleLength);
        track.addChunk(new QuickTimeChunk(firstSample, lastSample, sampleCount, 1), isSync);
    }

    @Override
    public void close() throws IOException {
        try {
            if (this.state == QuickTimeStreamStates.STARTED) {
                this.ensureOpen();
                if (this.state != QuickTimeStreamStates.FINISHED) {
                    this.mdatAtom.finish();
                    Date modificationTime = new Date();
                    long duration = this.getMovieDuration();
                    this.moovAtom = new QuickTimeSubCompositeAtom(this, "moov");
                    QuickTimeDataAtom mvhd = new QuickTimeDataAtom(this, "mvhd");
                    ((QuickTimeWriter)this).moovAtom.add(mvhd);
                    QuickTimeCompositeAtomWriteFilterOutputStream outputStream = mvhd.getOutputStream();
                    outputStream.writeByte(0);
                    outputStream.writeByte(0);
                    outputStream.writeByte(0);
                    outputStream.writeByte(0);
                    outputStream.writeMacTimestamp(this.creationTime);
                    outputStream.writeMacTimestamp(modificationTime);
                    outputStream.writeUInt(this.movieTimeScale);
                    outputStream.writeUInt(duration);
                    outputStream.writeFixed16D16(1.0);
                    outputStream.writeShort(256);
                    outputStream.write(new byte[10]);
                    outputStream.writeFixed16D16(1.0);
                    outputStream.writeFixed16D16(0.0);
                    outputStream.writeFixed2D30(0.0);
                    outputStream.writeFixed16D16(0.0);
                    outputStream.writeFixed16D16(1.0);
                    outputStream.writeFixed2D30(0.0);
                    outputStream.writeFixed16D16(0.0);
                    outputStream.writeFixed16D16(0.0);
                    outputStream.writeFixed2D30(1.0);
                    outputStream.writeInt(0);
                    outputStream.writeInt(0);
                    outputStream.writeInt(0);
                    outputStream.writeInt(0);
                    outputStream.writeInt(0);
                    outputStream.writeInt(0);
                    outputStream.writeUInt(this.tracks.size() + 1);
                    int trackCount = this.tracks.size();
                    for (int j = 0; j < trackCount; ++j) {
                        QuickTimeTrack track = this.tracks.get(j);
                        track.writeTrackAtoms(j, this.moovAtom, modificationTime);
                    }
                    this.moovAtom.finish();
                    this.state = QuickTimeStreamStates.FINISHED;
                }
            }
        }
        finally {
            if (this.state != QuickTimeStreamStates.CLOSED) {
                this.imageOutputStream.close();
                this.state = QuickTimeStreamStates.CLOSED;
            }
        }
    }

    private void ensureOpen() throws IOException {
        if (this.state == QuickTimeStreamStates.CLOSED) {
            throw new IOException("Stream closed");
        }
    }

    private void writeProlog() throws IOException {
        QuickTimeDataAtom ftypAtom = new QuickTimeDataAtom(this, "ftyp");
        QuickTimeCompositeAtomWriteFilterOutputStream ftypOut = ftypAtom.getOutputStream();
        ftypOut.writeType("qt  ");
        ftypOut.writeBCD4(2005);
        ftypOut.writeBCD2(3);
        ftypOut.writeBCD2(0);
        ftypOut.writeType("qt  ");
        ftypOut.writeInt(0);
        ftypOut.writeInt(0);
        ftypOut.writeInt(0);
        ftypAtom.finish();
    }
}

