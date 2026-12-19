package com.ownProject.rigflow.editor.audio;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.test.Test;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URISyntaxException;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Decoding of the audio formats the editor accepts. The recovered AudioLoadTask kept only the mp3 result, so wav and
 * ogg files always failed to load; the WAV reader must reject everything but 16-bit PCM with 1 or 2 channels.
 * The ogg and mp3 fixtures (src/test/resources/audio) are 0.5 s of a 440 Hz tone at 44.1 kHz made with ffmpeg.
 */
public class AudioDecoderTest {
    private static final int RATE = 44100, HALF_SECOND = RATE / 2;

    /** The files the test made; deleteTemporaryFiles removes them (deleteOnExit does not run: the test runner ends the JVM with Runtime.halt). */
    private static final java.util.List<File> temporaryFiles = new java.util.ArrayList<>();

    private static void deleteTemporaryFiles() {
        for (File f : temporaryFiles) f.delete();
        temporaryFiles.clear();
    }

    private static File wav(int channels, int bits, int frames) throws IOException {
        File f = File.createTempFile("rigflow-test", ".wav");
        temporaryFiles.add(f);
        int blockAlign = channels * bits / 8, dataSize = frames * blockAlign;
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(f))) {
            out.writeBytes("RIFF");
            out.writeInt(Integer.reverseBytes(36 + dataSize));
            out.writeBytes("WAVEfmt ");
            out.writeInt(Integer.reverseBytes(16));
            out.writeShort(Short.reverseBytes((short)1));
            out.writeShort(Short.reverseBytes((short)channels));
            out.writeInt(Integer.reverseBytes(RATE));
            out.writeInt(Integer.reverseBytes(RATE * blockAlign));
            out.writeShort(Short.reverseBytes((short)blockAlign));
            out.writeShort(Short.reverseBytes((short)bits));
            out.writeBytes("data");
            out.writeInt(Integer.reverseBytes(dataSize));
            for (int i = 0; i < frames; i++) {
                short sample = (short)(12000 * Math.sin(2 * Math.PI * 440 * i / RATE));
                for (int c = 0; c < channels; c++) {
                    if (bits == 16) out.writeShort(Short.reverseBytes(sample));
                    else out.writeByte(128 + (sample >> 8));
                }
            }
        }
        return f;
    }

    private static FileHandle resource(String name) throws URISyntaxException {
        return new FileHandle(new File(AudioDecoderTest.class.getResource("/audio/" + name).toURI()));
    }

    private static int samples(java.nio.ByteBuffer data) {
        return data.limit() / 2; // 16-bit
    }

    @Test
    public void monoWav() throws Throwable {
        try {
            PcmAudioBuffer b = new AudioDecoder().decode(new FileHandle(wav(1, 16, HALF_SECOND)));
            assertEquals("samples", HALF_SECOND, samples(b.leftData));
            assertFalse("mono", b.isStereo());
            assertEquals("rate", RATE, b.sampleRate);
        } finally {
            deleteTemporaryFiles();
        }
    }

    @Test
    public void stereoWav() throws Throwable {
        try {
            PcmAudioBuffer b = new AudioDecoder().decode(new FileHandle(wav(2, 16, HALF_SECOND)));
            assertTrue("stereo", b.isStereo());
            assertEquals("left samples", HALF_SECOND, samples(b.leftData));
            assertEquals("right samples", HALF_SECOND, samples(b.rightData));
        } finally {
            deleteTemporaryFiles();
        }
    }

    @Test
    public void wavWithMoreThanTwoChannelsIsRejected() throws Throwable {
        File f = wav(4, 16, 1000);
        try {
            Throwable e = assertThrows("4 channels", Throwable.class, () -> new AudioDecoder().decode(new FileHandle(f)));
            assertTrue("message names the channel rule: " + e.getMessage(), e.getMessage().contains("1 or 2 channels"));
        } finally {
            deleteTemporaryFiles();
        }
    }

    @Test
    public void eightBitWavIsRejected() throws Throwable {
        File f = wav(1, 8, 1000);
        try {
            Throwable e = assertThrows("8-bit", Throwable.class, () -> new AudioDecoder().decode(new FileHandle(f)));
            assertTrue("message names the PCM rule: " + e.getMessage(), e.getMessage().contains("16-bit PCM"));
        } finally {
            deleteTemporaryFiles();
        }
    }

    @Test
    public void monoOgg() throws Throwable {
        PcmAudioBuffer b = new AudioDecoder().decode(resource("tone-mono.ogg"));
        assertFalse("mono", b.isStereo());
        assertNear("samples", HALF_SECOND, samples(b.leftData), 2048);
    }

    @Test
    public void stereoOgg() throws Throwable {
        PcmAudioBuffer b = new AudioDecoder().decode(resource("tone-stereo.ogg"));
        assertTrue("stereo", b.isStereo());
        assertNear("left samples", HALF_SECOND, samples(b.leftData), 2048);
        assertEquals("both channels", samples(b.leftData), samples(b.rightData));
    }

    @Test
    public void monoMp3() throws Throwable {
        PcmAudioBuffer b = new AudioDecoder().decode(resource("tone-mono.mp3"));
        assertNear("samples", HALF_SECOND, samples(b.leftData), 1152 * 3);
        assertTrue("not silent", peak(b) > 5000);
    }

    @Test
    public void stereoMp3() throws Throwable {
        PcmAudioBuffer b = new AudioDecoder().decode(resource("tone-stereo.mp3"));
        assertTrue("stereo", b.isStereo());
        assertNear("left samples", HALF_SECOND, samples(b.leftData), 1152 * 3);
    }

    @Test
    public void unsupportedFormatIsRejected() throws Throwable {
        File f = File.createTempFile("rigflow-test", ".flac");
        temporaryFiles.add(f);
        try {
            RuntimeException ex = assertThrows("flac", RuntimeException.class, () -> new AudioDecoder().decode(new FileHandle(f)));
            assertTrue("unsupported format message: " + ex.getMessage(),
                    ex.getMessage() != null && ex.getMessage().contains("Unsupported audio format"));
        } finally {
            deleteTemporaryFiles();
        }
    }

    private static int peak(PcmAudioBuffer b) {
        java.nio.ShortBuffer s = b.leftData.duplicate().order(b.leftData.order()).asShortBuffer();
        int peak = 0;
        while (s.hasRemaining()) peak = Math.max(peak, Math.abs(s.get()));
        return peak;
    }

    private static void assertNear(String message, int expected, int actual, int tolerance) {
        assertTrue(message + ": expected about " + expected + " (+/-" + tolerance + ") but was " + actual, Math.abs(expected - actual) <= tolerance);
    }
}
