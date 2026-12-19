package com.ownProject.rigflow.editor.lib.media;

import java.awt.image.IndexColorModel;
import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteOrder;
import java.util.ArrayList;
import javax.imageio.stream.ImageOutputStream;

public class AviOutputStream extends AbstractAviStream implements Closeable {
    private int state = AviStreamState.FINISHED;
    private AviCompositeChunk riffChunk;
    private AviCompositeChunk moviChunk;
    private AviFixedSizeDataChunk avihChunk;
    private ArrayList<AviSample> idx1Samples = new ArrayList<>();

    public AviOutputStream(ImageOutputStream out) throws IOException {
        this.imageOutputStream = out;
        this.streamOffset = out.getStreamPosition();
        out.setByteOrder(ByteOrder.LITTLE_ENDIAN);
    }

    public final int addVideoTrack(String fccHandler, long timeScale, long frameRate, int frameWidth, int frameHeight, int depth, int syncInterval) throws IOException {
        this.ensureFinished();
        if (fccHandler == null || fccHandler.length() != 4) {
            throw new IllegalArgumentException("fccHandler must be 4 characters long:" + fccHandler);
        }
        AviVideoTrack aviVideoTrack = new AviVideoTrack(this.tracks.size(), fccHandler, new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, fccHandler, VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.WIDTH_KEY, frameWidth, VideoFormatKeys.HEIGHT_KEY, frameHeight, VideoFormatKeys.DEPTH_KEY, depth, VideoFormatKeys.FIXED_FRAME_RATE_KEY, Boolean.TRUE, VideoFormatKeys.FRAME_RATE_KEY, new Rational(frameRate, timeScale)));
        aviVideoTrack.scale = timeScale;
        aviVideoTrack.rate = frameRate;
        aviVideoTrack.syncInterval = syncInterval;
        aviVideoTrack.frameLeft = 0;
        aviVideoTrack.frameTop = 0;
        aviVideoTrack.frameRight = frameWidth;
        aviVideoTrack.frameBottom = frameHeight;
        aviVideoTrack.bitCount = depth;
        aviVideoTrack.planes = 1;
        if (depth == 4) {
            byte[] grayLevels = new byte[16];
            for (int j = 0; j < grayLevels.length; ++j) {
                int colorIndex = j;
                grayLevels[colorIndex] = (byte)(colorIndex << 4 | j);
            }
            aviVideoTrack.palette = new IndexColorModel(4, 16, grayLevels, grayLevels, grayLevels);
        } else if (depth == 8) {
            byte[] colorLevels = new byte[256];
            int nextIndex = 0;
            while (nextIndex < colorLevels.length) {
                int levelIndex = nextIndex++;
                colorLevels[levelIndex] = (byte)levelIndex;
            }
            aviVideoTrack.palette = new IndexColorModel(8, 256, colorLevels, colorLevels, colorLevels);
        }
        this.tracks.add(aviVideoTrack);
        return this.tracks.size() - 1;
    }

    public final int addAudioTrack(int waveFormatTag, long timeScale, long sampleRate, int channelCount, int sampleSizeInBits, boolean isCompressed, int frameDuration, int frameSize) throws IOException {
        this.ensureFinished();
        if (timeScale < 1L || timeScale > 0x200000000L) {
            throw new IllegalArgumentException("timeScale must be between 1 and 2^32:" + timeScale);
        }
        if (channelCount != 1 && channelCount != 2) {
            throw new IllegalArgumentException("numberOfChannels must be 1 or 2: " + channelCount);
        }
        if (sampleSizeInBits != 8 && sampleSizeInBits != 16) {
            throw new IllegalArgumentException("sampleSize must be 8 or 16: " + sampleSizeInBits);
        }
        AviAudioTrack aviAudioTrack = new AviAudioTrack(this.tracks.size(), "\u0000\u0000\u0000\u0000");
        aviAudioTrack.formatTag = waveFormatTag;
        float samplesPerTimeUnit = (float)sampleRate / (float)timeScale;
        aviAudioTrack.mediaFormat = new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.AUDIO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, FourCc.fourCcToString(waveFormatTag), AudioFormatKeys.SAMPLE_RATE, Rational.valueOf(samplesPerTimeUnit), AudioFormatKeys.SAMPLE_SIZE_IN_BITS, sampleSizeInBits, AudioFormatKeys.CHANNELS, channelCount, AudioFormatKeys.FRAME_SIZE, frameSize, VideoFormatKeys.FRAME_RATE_KEY, Rational.valueOf(samplesPerTimeUnit), AudioFormatKeys.SIGNED, sampleSizeInBits != 8, AudioFormatKeys.BYTE_ORDER, ByteOrder.LITTLE_ENDIAN);
        aviAudioTrack.scale = (int)timeScale;
        aviAudioTrack.rate = sampleRate;
        aviAudioTrack.samplesPerSec = sampleRate / timeScale;
        aviAudioTrack.channels = channelCount;
        aviAudioTrack.avgBytesPerSec = aviAudioTrack.samplesPerSec * frameSize;
        aviAudioTrack.blockAlign = aviAudioTrack.channels * sampleSizeInBits / 8;
        aviAudioTrack.bitsPerSample = sampleSizeInBits;
        this.tracks.add(aviAudioTrack);
        return this.tracks.size() - 1;
    }

    protected final void ensureStarted() throws IOException {
        if (this.state != AviStreamState.STARTED) {
            this.riffChunk = new AviCompositeChunk(this, "RIFF", "AVI ");
            AviCompositeChunk hdrlChunk = new AviCompositeChunk(this, "LIST", "hdrl");
            this.riffChunk.add(hdrlChunk);
            this.avihChunk = new AviFixedSizeDataChunk(this, "avih", 56L);
            this.avihChunk.seekToEndOfChunk();
            hdrlChunk.add(this.avihChunk);
            for (AviTrack aviTrack : this.tracks) {
                AviCompositeChunk strlChunk = new AviCompositeChunk(this, "LIST", "strl");
                hdrlChunk.add(strlChunk);
                aviTrack.strhChunk = new AviFixedSizeDataChunk(this, "strh", 56L);
                aviTrack.strhChunk.seekToEndOfChunk();
                strlChunk.add(aviTrack.strhChunk);
                aviTrack.strfChunk = new AviFixedSizeDataChunk(this, "strf", aviTrack.getStrfSize());
                aviTrack.strfChunk.seekToEndOfChunk();
                strlChunk.add(aviTrack.strfChunk);
                for (RiffChunk extraChunk : aviTrack.extraHeaders) {
                    AviDataChunk aviDataChunk = new AviDataChunk(this, FourCc.fourCcToString(extraChunk.id), extraChunk.size);
                    ImageOutputStream imageOutputStream = aviDataChunk.getOutputStream();
                    imageOutputStream.write(extraChunk.data);
                    aviDataChunk.finish();
                    strlChunk.add(aviDataChunk);
                }
                if (aviTrack.name == null) continue;
                byte[] bytes = (aviTrack.name + "\u0000").getBytes("ASCII");
                AviDataChunk aviDataChunk = new AviDataChunk(this, "strn", bytes.length);
                ImageOutputStream outputStream = aviDataChunk.getOutputStream();
                outputStream.write(bytes);
                aviDataChunk.finish();
                strlChunk.add(aviDataChunk);
            }
            this.moviChunk = new AviCompositeChunk(this, "LIST", "movi");
            this.riffChunk.add(this.moviChunk);
            this.state = AviStreamState.STARTED;
        }
    }

    private void ensureFinished() throws IOException {
        if (this.state != AviStreamState.FINISHED) {
            throw new IllegalStateException("Writer is in illegal state for this operation.");
        }
    }

    public final void writePalette(int trackIndex, byte[] data, int dataOffset, int dataLength, boolean isKeyframe) throws IOException {
        AviTrack aviTrack = this.tracks.get(trackIndex);
        if (!(aviTrack instanceof AviVideoTrack)) {
            throw new IllegalArgumentException("Error: track " + trackIndex + " is not a video track.");
        }
        if (!isKeyframe && aviTrack.samples.isEmpty()) {
            throw new IllegalStateException("The first sample in a track must be a keyframe.");
        }
        AviVideoTrack paletteChunk = (AviVideoTrack)aviTrack;
        aviTrack.flags |= 0x10000;
        AviDataChunk aviDataChunk = new AviDataChunk(this, paletteChunk.twoCC + "pc");
        long chunkOffset = this.getRelativeStreamPosition();
        ImageOutputStream imageOutputStream = aviDataChunk.getOutputStream();
        imageOutputStream.write(data, dataOffset, dataLength);
        this.moviChunk.add(aviDataChunk);
        aviDataChunk.finish();
        long chunkLength = this.getRelativeStreamPosition() - chunkOffset;
        AviSample aviSample = new AviSample(aviDataChunk.chunkType, 0, chunkOffset, chunkLength, isKeyframe);
        aviTrack.addSample(aviSample);
        this.idx1Samples.add(aviSample);
        this.getRelativeStreamPosition();
    }

    private void writeSample(int trackIndex, byte[] data, int dataOffset, int dataLength, boolean isKeyframe) throws IOException {
        this.ensureStarted();
        AviTrack aviTrack = this.tracks.get(trackIndex);
        if (!isKeyframe && aviTrack.samples.isEmpty()) {
            throw new IllegalStateException("The first sample in a track must be a keyframe.");
        }
        if (isKeyframe && 0 != (aviTrack.flags & 0x10000)) {
            throw new IllegalStateException("Only palette changes can be marked as keyframe.");
        }
        AviDataChunk aviDataChunk = new AviDataChunk(this, aviTrack.getSampleChunkType(isKeyframe), dataLength);
        this.moviChunk.add(aviDataChunk);
        ImageOutputStream imageOutputStream = aviDataChunk.getOutputStream();
        long chunkOffset = this.getRelativeStreamPosition();
        imageOutputStream.write(data, dataOffset, dataLength);
        long chunkLength = this.getRelativeStreamPosition() - chunkOffset;
        aviDataChunk.finish();
        AviSample sample = new AviSample(aviDataChunk.chunkType, 1, chunkOffset, chunkLength, isKeyframe);
        aviTrack.addSample(sample);
        this.idx1Samples.add(sample);
        if (this.getRelativeStreamPosition() > 0x100000000L) {
            throw new IOException("AVI file is larger than 4 GB");
        }
    }

    public final void writeSamples(int trackIndex, int sampleCount, byte[] data, int dataOffset, int dataLength, boolean isKeyframe) throws IOException {
        this.ensureStarted();
        AviTrack aviTrack = this.tracks.get(trackIndex);
        if (aviTrack.aviTrackType == AviTrackType.AUDIO) {
            AviDataChunk aviDataChunk = new AviDataChunk(this, aviTrack.getSampleChunkType(isKeyframe), dataLength);
            this.moviChunk.add(aviDataChunk);
            ImageOutputStream sample = aviDataChunk.getOutputStream();
            long chunkOffset = this.getRelativeStreamPosition();
            sample.write(data, dataOffset, dataLength);
            long chunkLength = this.getRelativeStreamPosition() - chunkOffset;
            aviDataChunk.finish();
            AviSample aviSample = new AviSample(aviDataChunk.chunkType, sampleCount, chunkOffset, chunkLength, isKeyframe | aviTrack.samples.isEmpty());
            aviTrack.addSample(aviSample);
            this.idx1Samples.add(aviSample);
            aviTrack.length += (long)sampleCount;
            if (this.getRelativeStreamPosition() > 0x100000000L) {
                throw new IOException("AVI file is larger than 4 GB");
            }
        } else {
            for (int j = 0; j < sampleCount; ++j) {
                this.writeSample(trackIndex, data, dataOffset, dataLength / sampleCount, isKeyframe);
                dataOffset += dataLength / sampleCount;
            }
        }
    }

    @Override
    public void close() throws IOException {
        if (this.state == AviStreamState.STARTED) {
            if (this.state == AviStreamState.CLOSED) {
                throw new IOException("Stream closed");
            }
            if (this.state != AviStreamState.FINISHED) {
                this.moviChunk.finish();
                this.writeEpilog();
                this.state = AviStreamState.FINISHED;
            }
        }
        if (this.state != AviStreamState.CLOSED) {
            this.imageOutputStream.close();
            this.state = AviStreamState.CLOSED;
        }
    }

    private void writeEpilog() throws IOException {
        AviDataChunk idx1Chunk = new AviDataChunk(this, "idx1");
        this.riffChunk.add(idx1Chunk);
        ImageOutputStream imageOutputStream = idx1Chunk.getOutputStream();
        long moviListOffset = this.moviChunk.offset + 16L;
        this.idx1Samples.size();
        for (AviSample indexSample : this.idx1Samples) {
            imageOutputStream.writeInt(AviOutputStream.typeToInt(indexSample.chunkType));
            imageOutputStream.writeInt((indexSample.chunkType.endsWith("pc") ? 256 : 0) | (indexSample.isKeyframe ? 16 : 0));
            imageOutputStream.writeInt((int)(indexSample.offset - moviListOffset));
            imageOutputStream.writeInt((int)indexSample.length);
        }
        idx1Chunk.finish();
        this.avihChunk.seekToStartOfData();
        imageOutputStream = this.avihChunk.getOutputStream();
        long largestBufferSize = 0L;
        long maxValue = 0L;
        for (AviTrack aviTrack : this.tracks) {
            long trackDuration = 0L;
            for (AviSample durationSample : aviTrack.samples) {
                trackDuration += (long)durationSample.duration;
            }
            maxValue = Math.max(maxValue, trackDuration);
            for (AviSample sizeSample : aviTrack.samples) {
                if (sizeSample.length <= largestBufferSize) continue;
                largestBufferSize = sizeSample.length;
            }
        }
        AviTrack firstTrack = this.tracks.get(0);
        imageOutputStream.writeInt((int)(1000000L * firstTrack.scale / firstTrack.rate));
        imageOutputStream.writeInt(0);
        imageOutputStream.writeInt(0);
        imageOutputStream.writeInt(16);
        imageOutputStream.writeInt(firstTrack.samples.size());
        imageOutputStream.writeInt(0);
        imageOutputStream.writeInt(this.tracks.size());
        imageOutputStream.writeInt((int)largestBufferSize);
        int maxWidth = 0;
        int maxHeight = 0;
        for (AviTrack frameTrack : this.tracks) {
            maxWidth = Math.max(maxWidth, Math.max(frameTrack.frameLeft, frameTrack.frameRight));
            maxHeight = Math.max(maxHeight, Math.max(frameTrack.frameTop, frameTrack.frameBottom));
        }
        imageOutputStream.writeInt(maxWidth);
        imageOutputStream.writeInt(maxHeight);
        imageOutputStream.writeInt(0);
        imageOutputStream.writeInt(0);
        imageOutputStream.writeInt(0);
        imageOutputStream.writeInt(0);
        for (AviTrack streamTrack : this.tracks) {
            streamTrack.strhChunk.seekToStartOfData();
            imageOutputStream = streamTrack.strhChunk.getOutputStream();
            imageOutputStream.writeInt(AviOutputStream.typeToInt(streamTrack.aviTrackType.fourCC));
            imageOutputStream.writeInt(AviOutputStream.typeToInt(streamTrack.fourCC));
            imageOutputStream.writeInt(streamTrack.flags);
            imageOutputStream.writeShort(streamTrack.priority);
            imageOutputStream.writeShort(streamTrack.language);
            imageOutputStream.writeInt((int)streamTrack.initialFrames);
            imageOutputStream.writeInt((int)streamTrack.scale);
            imageOutputStream.writeInt((int)streamTrack.rate);
            imageOutputStream.writeInt((int)streamTrack.startTime);
            imageOutputStream.writeInt((int)streamTrack.length);
            maxValue = 0L;
            long commonSampleSize = -1L;
            for (AviSample aviSample : streamTrack.samples) {
                if (aviSample.length > maxValue) {
                    maxValue = aviSample.length;
                }
                if (commonSampleSize == -1L) {
                    commonSampleSize = aviSample.length;
                    continue;
                }
                if (commonSampleSize == aviSample.length) continue;
                commonSampleSize = 0L;
            }
            if (commonSampleSize == -1L) {
                commonSampleSize = 0L;
            }
            imageOutputStream.writeInt((int)maxValue);
            imageOutputStream.writeInt(streamTrack.quality);
            imageOutputStream.writeInt(streamTrack instanceof AviAudioTrack ? ((AviAudioTrack)streamTrack).blockAlign : (int)commonSampleSize);
            imageOutputStream.writeShort(streamTrack.frameLeft);
            imageOutputStream.writeShort(streamTrack.frameTop);
            imageOutputStream.writeShort(streamTrack.frameRight);
            imageOutputStream.writeShort(streamTrack.frameBottom);
            if (streamTrack instanceof AviVideoTrack) {
                AviVideoTrack typedTrack = (AviVideoTrack)streamTrack;
                MediaFormat trackFormat = streamTrack.mediaFormat;
                streamTrack.strfChunk.seekToStartOfData();
                imageOutputStream = streamTrack.strfChunk.getOutputStream();
                imageOutputStream.writeInt(40);
                imageOutputStream.writeInt((Integer)trackFormat.get(VideoFormatKeys.WIDTH_KEY));
                imageOutputStream.writeInt((Integer)trackFormat.get(VideoFormatKeys.HEIGHT_KEY));
                imageOutputStream.writeShort(1);
                imageOutputStream.writeShort((Integer)trackFormat.get(VideoFormatKeys.DEPTH_KEY));
                String encoding = (String)trackFormat.get(VideoFormatKeys.ENCODING_KEY);
                if (encoding.equals("DIB ")) {
                    imageOutputStream.writeInt(0);
                } else if (encoding.equals("RLE ")) {
                    if ((Integer)trackFormat.get(VideoFormatKeys.DEPTH_KEY) == 8) {
                        imageOutputStream.writeInt(1);
                    } else {
                        if ((Integer)trackFormat.get(VideoFormatKeys.DEPTH_KEY) != 4) throw new UnsupportedOperationException("RLE only supports 4-bit and 8-bit images");
                        imageOutputStream.writeInt(2);
                    }
                } else {
                    imageOutputStream.writeInt(AviOutputStream.typeToInt((String)typedTrack.mediaFormat.get(VideoFormatKeys.ENCODING_KEY)));
                }
                int bytesPerPixel;
                if (encoding.equals("DIB ")) {
                    imageOutputStream.writeInt(0);
                } else if ((Integer)trackFormat.get(VideoFormatKeys.DEPTH_KEY) == 4) {
                    imageOutputStream.writeInt((Integer)trackFormat.get(VideoFormatKeys.WIDTH_KEY) * (Integer)trackFormat.get(VideoFormatKeys.HEIGHT_KEY) / 2);
                } else {
                    bytesPerPixel = Math.max(1, (Integer)trackFormat.get(VideoFormatKeys.DEPTH_KEY) / 8);
                    imageOutputStream.writeInt((Integer)trackFormat.get(VideoFormatKeys.WIDTH_KEY) * (Integer)trackFormat.get(VideoFormatKeys.HEIGHT_KEY) * bytesPerPixel);
                }
                imageOutputStream.writeInt(0);
                imageOutputStream.writeInt(0);
                imageOutputStream.writeInt(typedTrack.palette == null ? 0 : typedTrack.palette.getMapSize());
                imageOutputStream.writeInt(0);
                if (typedTrack.palette == null) continue;
                int mapSize = typedTrack.palette.getMapSize();
                for (bytesPerPixel = 0; bytesPerPixel < mapSize; ++bytesPerPixel) {
                    imageOutputStream.write(typedTrack.palette.getBlue(bytesPerPixel));
                    imageOutputStream.write(typedTrack.palette.getGreen(bytesPerPixel));
                    imageOutputStream.write(typedTrack.palette.getRed(bytesPerPixel));
                    imageOutputStream.write(0);
                }
                continue;
            }
            if (!(streamTrack instanceof AviAudioTrack)) continue;
            AviAudioTrack aviAudioTrack = (AviAudioTrack)streamTrack;
            streamTrack.strfChunk.seekToStartOfData();
            imageOutputStream = streamTrack.strfChunk.getOutputStream();
            imageOutputStream.writeShort(aviAudioTrack.formatTag);
            imageOutputStream.writeShort(aviAudioTrack.channels);
            imageOutputStream.writeInt((int)aviAudioTrack.samplesPerSec);
            imageOutputStream.writeInt((int)aviAudioTrack.avgBytesPerSec);
            imageOutputStream.writeShort(aviAudioTrack.blockAlign);
            imageOutputStream.writeShort(aviAudioTrack.bitsPerSample);
            imageOutputStream.writeShort(0);
        }
        this.riffChunk.finish();
    }
}

