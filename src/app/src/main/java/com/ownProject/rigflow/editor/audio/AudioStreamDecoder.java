package com.ownProject.rigflow.editor.audio;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.lib.lame.LameGlobalFlags;
import com.ownProject.rigflow.editor.lib.lame.LameParseOptions;
import com.ownProject.rigflow.editor.lib.mp3.Mp3MpgLibDecoder;
import com.ownProject.rigflow.editor.lib.mp3.Mp3MpglibState;
import com.ownProject.rigflow.editor.lib.mp3.Mp3StreamInfo;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.util.Arrays;

public class AudioStreamDecoder {
    private static final Charset ISO_8859_1 = Charset.forName("ISO-8859-1");
    private static final char[] LAYER2_INVALID_BITRATE_MODES = new char[]{'\u0000', '\u0007', '\u0007', '\u0007', '\u0000', '\u0007', '\u0000', '\u0000', '\u0000', '\u0000', '\u0000', '\b', '\b', '\b', '\b', '\b'};
    public LameParseOptions parseOptions;
    public Mp3MpgLibDecoder mpgLib;
    public int numSamplesRead;
    public RandomAccessFile musicIn;
    private Mp3MpglibState mpgState;

    public final void closeInputFile() {
        if (this.musicIn != null) {
            try {
                this.musicIn.close();
            }
            catch (IOException e) {
                throw new RuntimeException("Could not close sound file", e);
            }
        }
    }

    public final int getAudio(LameGlobalFlags globalFlags, float[][] buffer16) {
        int samplesRead = this.readSamplesMp3(globalFlags, this.musicIn, buffer16);
        if (samplesRead < 0) {
            return samplesRead;
        }
        if (globalFlags.numSamples != Integer.MAX_VALUE) {
            this.numSamplesRead += samplesRead;
        }
        return samplesRead;
    }

    private int readSamplesMp3(LameGlobalFlags globalFlags, RandomAccessFile randomAccessFile, float[][] buffer) {
        int samplesRead = this.decodeFromFile(randomAccessFile, buffer[0], buffer[1], this.parseOptions.mp3InputData);
        if (samplesRead < 0) {
            Arrays.fill(buffer[0], 0.0f);
            Arrays.fill(buffer[1], 0.0f);
            return 0;
        }
        if (globalFlags.numChannels != this.parseOptions.mp3InputData.channels) {
            if (this.parseOptions.silentLevel < 10) {
                System.err.printf("Error: number of channels has changed in %s - not supported\n", "MP3 file");
            }
            samplesRead = -1;
        }
        if (globalFlags.inSampleRate != this.parseOptions.mp3InputData.sampleRate) {
            if (this.parseOptions.silentLevel < 10) {
                System.err.printf("Error: sample frequency has changed in %s - not supported\n", "MP3 file");
            }
            samplesRead = -1;
        }
        return samplesRead;
    }

    public RandomAccessFile openSoundFile(LameGlobalFlags globalFlags, String inPath, AudioStreamInfo streamInfo) {
        globalFlags.numSamples = -1;
        try {
            this.musicIn = new RandomAccessFile(inPath, "r");
        }
        catch (FileNotFoundException e) {
            throw new RuntimeException(String.format("Could not find \"%s\".", inPath), e);
        }
        LameParseOptions parseOptions = this.parseOptions;
        if (this.decodeInitFile(this.musicIn, parseOptions.mp3InputData, streamInfo) == -1) {
            throw new RuntimeException(String.format("Error reading headers in mp3 input file %s.", inPath));
        }
        globalFlags.numChannels = parseOptions.mp3InputData.channels;
        globalFlags.inSampleRate = parseOptions.mp3InputData.sampleRate;
        globalFlags.numSamples = parseOptions.mp3InputData.sampleCount;
        if (globalFlags.numSamples == -1) {
            double fileSize = new File(inPath).length();
            if (fileSize >= 0.0 && parseOptions.mp3InputData.bitrate > 0) {
                double totalSeconds = fileSize * 8.0 / (1000.0 * parseOptions.mp3InputData.bitrate);
                int estimatedSamples;
                globalFlags.numSamples = estimatedSamples = (int)(totalSeconds * globalFlags.inSampleRate);
                parseOptions.mp3InputData.sampleCount = estimatedSamples;
            }
        }
        return this.musicIn;
    }

    private boolean isMpegSyncWord(byte[] header) {
        if ((header[0] & 255) != 255) {
            return false;
        }
        if ((header[1] & 224) != 224) {
            return false;
        }
        if ((header[1] & 24) == 8) {
            return false;
        }
        LameParseOptions options = this.parseOptions;
        switch (header[1] & 6) {
            default:
                return false;
            case 2:
                if (options.inputFormat != AudioFrameBuffer.MP3 && options.inputFormat != AudioFrameBuffer.MP123) {
                    return false;
                }
                options.inputFormat = AudioFrameBuffer.MP3;
                break;
            case 4:
                if (options.inputFormat != AudioFrameBuffer.MP2 && options.inputFormat != AudioFrameBuffer.MP123) {
                    return false;
                }
                options.inputFormat = AudioFrameBuffer.MP2;
                break;
            case 6:
                if (options.inputFormat != AudioFrameBuffer.MP1 && options.inputFormat != AudioFrameBuffer.MP123) {
                    return false;
                }
                options.inputFormat = AudioFrameBuffer.MP1;
        }
        return (header[1] & 6) != 0 && (header[2] & 240) != 240 && (header[2] & 12) != 12 && ((header[1] & 24) != 24 || (header[1] & 6) != 4 || (AudioStreamDecoder.LAYER2_INVALID_BITRATE_MODES[(header[2] & 255) >> 4] & 1 << ((header[3] & 255) >> 6)) == 0) && (header[3] & 3) != 2;
    }

    private int decodeInitFile(RandomAccessFile inputFile, Mp3StreamInfo mp3Data, AudioStreamInfo streamInfo) {
        while (true) {
            byte[] buffer = new byte[100];
            float[] pcmLeft = new float[1152];
            float[] pcmRight = new float[1152];
            boolean isFreeFormat = false;
            if (this.mpgState != null) {
                this.mpgLib.exitDecoder(this.mpgState);
            }
            this.mpgState = this.mpgLib.mpglibInterface.initDecoder();
            int readLength = 4;
            try {
                inputFile.readFully(buffer, 0, readLength);
            }
            catch (IOException headerReadError) {
                headerReadError.printStackTrace(System.out);
                return -1;
            }
            if (buffer[0] == 73 && buffer[1] == 68 && buffer[2] == 51) {
                if (this.parseOptions.silentLevel < 10) {
                    EditorGlobals.logInfo("ID3v2 found. Be aware that the ID3 tag is currently lost when transcoding.");
                }
                readLength = 6;
                try {
                    inputFile.readFully(buffer, 0, readLength);
                }
                catch (IOException id3HeaderReadError) {
                    id3HeaderReadError.printStackTrace(System.out);
                    return -1;
                }
                buffer[2] &= 127;
                buffer[3] &= 127;
                buffer[4] &= 127;
                buffer[5] &= 127;
                readLength = (((buffer[2] << 7) + buffer[3] << 7) + buffer[4] << 7) + buffer[5];
                try {
                    inputFile.skipBytes(readLength);
                }
                catch (IOException id3SkipError) {
                    id3SkipError.printStackTrace(System.out);
                    return -1;
                }
                readLength = 4;
                try {
                    inputFile.readFully(buffer, 0, readLength);
                }
                catch (IOException postId3ReadError) {
                    postId3ReadError.printStackTrace(System.out);
                    return -1;
                }
            }
            if (new String(buffer, AudioStreamDecoder.ISO_8859_1).startsWith("AiD\u0001")) {
                try {
                    inputFile.readFully(buffer, 0, 2);
                }
                catch (IOException albumIdLengthError) {
                    albumIdLengthError.printStackTrace(System.out);
                    return -1;
                }
                int albumIdLength = (buffer[0] & 255) + 256 * (buffer[1] & 255);
                if (this.parseOptions.silentLevel < 10) {
                    System.out.printf("Album ID found.  length=%d \n", albumIdLength);
                }
                try {
                    inputFile.skipBytes(albumIdLength - 6);
                }
                catch (IOException albumIdSkipError) {
                    albumIdSkipError.printStackTrace(System.out);
                    return -1;
                }
                try {
                    inputFile.readFully(buffer, 0, readLength);
                }
                catch (IOException postAlbumIdReadError) {
                    postAlbumIdReadError.printStackTrace(System.out);
                    return -1;
                }
            }
            readLength = 4;
            while (!this.isMpegSyncWord(buffer)) {
                for (int i = 0; i < readLength - 1; ++i) {
                    buffer[i] = buffer[i + 1];
                }
                try {
                    inputFile.readFully(buffer, readLength - 1, 1);
                }
                catch (IOException syncReadError) {
                    syncReadError.printStackTrace(System.out);
                    return -1;
                }
            }
            if ((buffer[2] & 240) == 0) {
                if (this.parseOptions.silentLevel < 10) {
                    EditorGlobals.logInfo("Input file is freeformat.");
                }
                isFreeFormat = true;
            }
            int decodeResult = this.mpgLib.decodeHeaders(this.mpgState, buffer, readLength, pcmLeft, pcmRight, mp3Data, streamInfo);
            if (decodeResult == -1) {
                return -1;
            }
            while (!mp3Data.isHeaderParsed) {
                try {
                    inputFile.readFully(buffer);
                }
                catch (IOException frameReadError) {
                    frameReadError.printStackTrace(System.out);
                    return -1;
                }
                decodeResult = this.mpgLib.decodeHeaders(this.mpgState, buffer, buffer.length, pcmLeft, pcmRight, mp3Data, streamInfo);
                if (decodeResult != -1) continue;
                return -1;
            }
            if (mp3Data.bitrate != 0 || isFreeFormat) break;
            if (this.parseOptions.silentLevel >= 10) continue;
            EditorGlobals.logError("Failed to sync!");
        }
        if (mp3Data.totalFrames <= 0) {
            mp3Data.sampleCount = -1;
        }
        return 0;
    }

    private int decodeFromFile(RandomAccessFile inputFile, float[] pcmLeft, float[] pcmRight, Mp3StreamInfo mp3Data) {
        int bytesRead = 0;
        byte[] buffer = new byte[1024];
        int decodeResult = this.mpgLib.decodeHeaders(this.mpgState, buffer, bytesRead, pcmLeft, pcmRight, mp3Data, new AudioStreamInfo());
        if (decodeResult != 0) {
            return decodeResult;
        }
        do {
            try {
                bytesRead = inputFile.read(buffer, 0, 1024);
            }
            catch (IOException e) {
                e.printStackTrace(System.out);
                return -1;
            }
            if (bytesRead <= 0) {
                decodeResult = this.mpgLib.decodeHeaders(this.mpgState, buffer, 0, pcmLeft, pcmRight, mp3Data, new AudioStreamInfo());
                if (decodeResult <= 0) {
                    this.mpgLib.exitDecoder(this.mpgState);
                    this.mpgState = null;
                    return -1;
                }
                break;
            }
            decodeResult = this.mpgLib.decodeHeaders(this.mpgState, buffer, bytesRead, pcmLeft, pcmRight, mp3Data, new AudioStreamInfo());
            if (decodeResult != -1) continue;
            this.mpgLib.exitDecoder(this.mpgState);
            this.mpgState = null;
            return -1;
        } while (decodeResult <= 0);
        return decodeResult;
    }
}

