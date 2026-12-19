package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.backends.lwjgl3.audio.Wav.WavInputStream;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.backend.OggInputStream;
import com.ownProject.rigflow.editor.files.OptimizedByteArrayOutputStream;
import com.ownProject.rigflow.editor.lib.lame.LameCodec;
import com.ownProject.rigflow.editor.lib.lame.LameGlobalFlags;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;

public final class AudioDecoder {
    private LameCodec mp3Decoder;
    private AudioStreamInfo streamInfo = new AudioStreamInfo();
    private float[][] pcmBuffer;
    private OptimizedByteArrayOutputStream leftOutput = new OptimizedByteArrayOutputStream(1024);
    private OptimizedByteArrayOutputStream rightOutput = new OptimizedByteArrayOutputStream(1024);
    private OggInputStream oggInputStream;

    /**
     * Decodes an ogg, wav or mp3 file by its extension. Throws when the format is not supported or the file has no
     * samples.
     */
    public PcmAudioBuffer decode(FileHandle file) throws Throwable {
        String extension = file.extension();
        PcmAudioBuffer buffer;
        if (extension.equalsIgnoreCase("ogg")) buffer = this.decodeOgg(file);
        else if (extension.equalsIgnoreCase("wav")) buffer = this.decodeWav(file);
        else if (extension.equalsIgnoreCase("mp3")) buffer = this.decodeMp3(file);
        else throw new RuntimeException("Unsupported audio format: " + file.path());
        if (buffer == null || buffer.leftData.limit() == 0) throw new RuntimeException("No samples.");
        return buffer;
    }

    PcmAudioBuffer decodeOgg(FileHandle fileHandle) {
        try {
            this.oggInputStream = new OggInputStream(fileHandle.read(), this.oggInputStream);
            OptimizedByteArrayOutputStream leftOutput = this.leftOutput;
            OptimizedByteArrayOutputStream rightOutput = this.rightOutput;
            leftOutput.reset();
            byte[] readBuffer = new byte[2048];
            if (this.oggInputStream.oggInfo.channels == 2) {
                rightOutput.reset();
                int stereoBytesRead;
                while (!this.oggInputStream.atEnd() && (stereoBytesRead = this.oggInputStream.read(readBuffer)) != -1) {
                    for (int j = 0; j < stereoBytesRead; j += 4) {
                        leftOutput.write(readBuffer[j]);
                        leftOutput.write(readBuffer[j + 1]);
                        rightOutput.write(readBuffer[j + 2]);
                        rightOutput.write(readBuffer[j + 3]);
                    }
                }
                ByteBuffer leftBuffer = BufferUtils.newByteBuffer(leftOutput.size());
                leftBuffer.put(leftOutput.getBuf(), 0, leftOutput.size());
                leftBuffer.flip();
                ByteBuffer rightBuffer = BufferUtils.newByteBuffer(rightOutput.size());
                rightBuffer.put(rightOutput.getBuf(), 0, rightOutput.size());
                rightBuffer.flip();
                return new PcmAudioBuffer(this.oggInputStream.oggInfo.rate, leftBuffer, rightBuffer);
            }
            int bytesRead;
            while (!this.oggInputStream.atEnd() && (bytesRead = this.oggInputStream.read(readBuffer)) != -1) {
                leftOutput.write(readBuffer, 0, bytesRead);
            }
            ByteBuffer monoBuffer = BufferUtils.newByteBuffer(leftOutput.size());
            monoBuffer.put(leftOutput.getBuf(), 0, leftOutput.size());
            monoBuffer.flip();
            return new PcmAudioBuffer(this.oggInputStream.oggInfo.rate, monoBuffer, null);
        }
        finally {
            StreamUtils.closeQuietly(this.oggInputStream);
        }
    }

    PcmAudioBuffer decodeWav(FileHandle fileHandle) throws IOException {
        WavInputStream wavStream = new WavInputStream(fileHandle);
        try {
            if (wavStream.type != 1 || wavStream.bitDepth != 16) {
                // The decoder below reads 16-bit PCM only (the editor's old WAV reader rejected everything else).
                throw new GdxRuntimeException("WAV files must be 16-bit PCM: " + fileHandle);
            }
            if (wavStream.channels != 1 && wavStream.channels != 2) {
                throw new GdxRuntimeException("WAV files must have 1 or 2 channels: " + wavStream.channels);
            }
            byte[] readBuffer = new byte[2048];
            if (wavStream.channels == 2) {
                int channelSize = wavStream.dataRemaining / 2;
                ByteBuffer leftBuffer = BufferUtils.newByteBuffer(channelSize);
                ByteBuffer rightBuffer = BufferUtils.newByteBuffer(channelSize);
                int bytesRead;
                while ((bytesRead = wavStream.read(readBuffer)) != -1) {
                    for (int j = 0; j < bytesRead; j += 4) {
                        leftBuffer.put(readBuffer[j]);
                        leftBuffer.put(readBuffer[j + 1]);
                        rightBuffer.put(readBuffer[j + 2]);
                        rightBuffer.put(readBuffer[j + 3]);
                    }
                }
                leftBuffer.flip();
                rightBuffer.flip();
                return new PcmAudioBuffer(wavStream.sampleRate, leftBuffer, rightBuffer);
            }
            ByteBuffer pcmData = BufferUtils.newByteBuffer(wavStream.dataRemaining);
            int bytesRead;
            while ((bytesRead = wavStream.read(readBuffer)) != -1) {
                pcmData.put(readBuffer, 0, bytesRead);
            }
            pcmData.flip();
            return new PcmAudioBuffer(wavStream.sampleRate, pcmData, null);
        }
        finally {
            StreamUtils.closeQuietly(wavStream);
        }
    }

    PcmAudioBuffer decodeMp3(FileHandle fileHandle) throws Throwable {
        try {
            if (this.mp3Decoder == null) {
                this.mp3Decoder = new LameCodec();
                this.mp3Decoder.globalFlags.writeId3TagAutomatic = false;
                this.mp3Decoder.initParams();
                this.mp3Decoder.parseOptions.inputFormat = AudioFrameBuffer.MP3;
                this.mp3Decoder.parseOptions.silentLevel = 10;
                this.pcmBuffer = new float[2][1152];
            }
            LameCodec mp3Decoder = this.mp3Decoder;
            AudioStreamInfo streamInfo = this.streamInfo;
            String path = fileHandle.path();
            LameGlobalFlags globalFlags = mp3Decoder.globalFlags;
            AudioStreamDecoder audioStreamDecoder = mp3Decoder.audioStreamDecoder;
            audioStreamDecoder.numSamplesRead = 0;
            audioStreamDecoder.musicIn = audioStreamDecoder.openSoundFile(globalFlags, path, streamInfo);
            int bufferSize = mp3Decoder.parseOptions.mp3InputData.sampleCount << 1;
            ByteBuffer byteBuffer = BufferUtils.newByteBuffer(bufferSize);
            ShortBuffer shortBuffer = byteBuffer.asShortBuffer();
            float[][] pcm = this.pcmBuffer;
            float[] leftPcm = pcm[0];
            if (globalFlags.numChannels == 2) {
                ByteBuffer rightBuffer = BufferUtils.newByteBuffer(bufferSize);
                ShortBuffer rightSamples = rightBuffer.asShortBuffer();
                float[] rightPcm = pcm[1];
                while (true) {
                    int samplesDecoded = audioStreamDecoder.getAudio(globalFlags, pcm);
                    if (shortBuffer.position() + samplesDecoded > shortBuffer.capacity()) {
                        samplesDecoded = shortBuffer.capacity() - shortBuffer.position();
                    }
                    if (samplesDecoded <= 0) break;
                    for (int j = 0; j < samplesDecoded; ++j) {
                        shortBuffer.put((short)leftPcm[j]);
                        rightSamples.put((short)rightPcm[j]);
                    }
                }
                return new PcmAudioBuffer(globalFlags.inSampleRate, byteBuffer, rightBuffer);
            }
            while (true) {
                int samplesDecoded = audioStreamDecoder.getAudio(globalFlags, pcm);
                if (shortBuffer.position() + samplesDecoded > shortBuffer.capacity()) {
                    samplesDecoded = shortBuffer.capacity() - shortBuffer.position();
                }
                if (samplesDecoded <= 0) break;
                for (int j = 0; j < samplesDecoded; ++j) {
                    shortBuffer.put((short)leftPcm[j]);
                }
            }
            return new PcmAudioBuffer(globalFlags.inSampleRate, byteBuffer, null);
        }
        finally {
            if (this.mp3Decoder != null) {
                try {
                    this.mp3Decoder.audioStreamDecoder.closeInputFile();
                }
                catch (Throwable ignored) {
                    // closing is best effort: the decoder is released below either way
                }
            }
            this.mp3Decoder.close();
            this.mp3Decoder = null;
        }
    }
}

