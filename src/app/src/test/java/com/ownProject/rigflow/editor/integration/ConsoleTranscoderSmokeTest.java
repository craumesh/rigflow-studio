package com.ownProject.rigflow.editor.integration;

import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The launcher's ConsoleTranscoder (src/launcher, internal) passes the UTF-8 bytes that System.out and System.err get on to
 * the original console stream in that stream's own charset. Runs only with
 * {@code ./build.sh smoke}: the class is loaded from build/libs/rigflow-launcher.jar through a URLClassLoader, it is not on
 * the test classpath.
 * <p>
 * The console is a PrintStream over a BufferedOutputStream over a ByteArrayOutputStream (the sink): bytes reach the sink only
 * when the transcoder flushes the console, so a missing flush fails the cases that read the sink without calling flush().
 * The console is not autoflush, so the only thing that gets bytes to the sink is the transcoder's flush (the JDK's autoflush
 * PrintStream flushes on every print, so it could not tell a missing flush apart).
 */
public class ConsoleTranscoderSmokeTest {
    private static final String CONSOLE_CHARSET = "x-windows-949";
    private static final String TRANSCODER = "com.ownProject.rigflow.editor.launcher.internal.ConsoleTranscoder";
    private static final int CHUNK = 8192;

    private static final class Rig implements Closeable {
        final ByteArrayOutputStream sink = new ByteArrayOutputStream();
        final OutputStream transcoder;
        private final URLClassLoader loader;

        Rig() throws Exception {
            String jars = System.getProperty("rigflow.smoke.jars");
            assertNotNull("-Drigflow.smoke.jars (run ./build.sh smoke)", jars);
            File launcher = new File(jars, "rigflow-launcher.jar");
            assertTrue(launcher + " exists (./build.sh smoke builds it)", launcher.isFile());
            // the parent of the system class loader is the platform class loader: no launcher class from the test classpath
            loader = new URLClassLoader(new URL[] {launcher.toURI().toURL()}, ClassLoader.getSystemClassLoader().getParent());
            try {
                PrintStream console = new PrintStream(new BufferedOutputStream(sink), false, CONSOLE_CHARSET);
                Constructor<?> constructor = loader.loadClass(TRANSCODER).getConstructor(PrintStream.class);
                transcoder = (OutputStream)constructor.newInstance(console);
            } catch (Throwable t) {
                loader.close();
                throw t;
            }
        }

        @Override
        public void close() throws IOException {
            loader.close();
        }
    }

    /** ASCII up to byte 8191, then Hangul so that the first Hangul character (3 bytes) straddles the 8192 border and the border at 16384 cuts another one. */
    private static String longText() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < CHUNK - 1; i++) text.append((char)('a' + i % 26));
        text.append('가').append('x');
        for (int i = 0; i < 4000; i++) {
            text.append((char)(0xAC00 + (i * 37) % 11172));
            if (i % 40 == 39) text.append("\r\n");
        }
        text.append("end");
        return text.toString();
    }

    private static void assertBytes(String what, byte[] expected, byte[] actual) {
        if (Arrays.equals(expected, actual)) return;
        int i = 0;
        while (i < expected.length && i < actual.length && expected[i] == actual[i]) i++;
        fail(what + ": 바이트가 다름. 기대 " + expected.length + "바이트, 실제 " + actual.length + "바이트, 처음 다른 위치 " + i
                + (i < expected.length ? ", 기대 0x" + Integer.toHexString(expected[i] & 0xFF) : "")
                + (i < actual.length ? ", 실제 0x" + Integer.toHexString(actual[i] & 0xFF) : ""));
    }

    private static byte[] expected(String text) throws Exception {
        return text.getBytes(CONSOLE_CHARSET);
    }

    @Test(timeout = 60000)
    public void a_oneBigWriteAndEightKilobyteChunks() throws Exception {
        String text = longText();
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        assertTrue("시험 문자열은 UTF-8로 " + CHUNK + "바이트를 넘어야 함: " + utf8.length, utf8.length > 2 * CHUNK);
        assertTrue("8192 경계에 멀티바이트 문자가 걸려야 함", (utf8[CHUNK - 1] & 0xC0) != 0 && (utf8[CHUNK] & 0xC0) == 0x80);
        try (Rig rig = new Rig()) {
            rig.transcoder.write(utf8, 0, utf8.length);
            assertBytes("한 번에 write", expected(text), rig.sink.toByteArray());
        }
        try (Rig rig = new Rig()) {
            for (int offset = 0; offset < utf8.length; offset += CHUNK) {
                rig.transcoder.write(utf8, offset, Math.min(CHUNK, utf8.length - offset));
            }
            assertBytes(CHUNK + "바이트 단위로 여러 번 write", expected(text), rig.sink.toByteArray());
        }
    }

    @Test(timeout = 60000)
    public void b_oneByteAtATime() throws Exception {
        String text = longText();
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        try (Rig rig = new Rig()) {
            for (byte b : utf8) rig.transcoder.write(b);
            assertBytes("1바이트씩 write(int)", expected(text), rig.sink.toByteArray());
        }
    }

    @Test(timeout = 30000)
    public void c_characterThatTheConsoleCannotEncodeBecomesQuestionMark() throws Exception {
        if (Charset.forName(CONSOLE_CHARSET).newEncoder().canEncode('é')) {
            throw new TestRunner.SkipException(CONSOLE_CHARSET + " 가 U+00E9를 인코딩할 수 있음: '?' 대체를 볼 수 없음");
        }
        String text = "Café 가나다 é!\n";
        byte[] want = expected(text);
        assertTrue("기대값에 대체 문자 '?'(0x3F)가 있음", new String(want, StandardCharsets.ISO_8859_1).indexOf('?') >= 0);
        try (Rig rig = new Rig()) {
            byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
            rig.transcoder.write(utf8, 0, utf8.length);
            assertBytes("MS949에 없는 문자", want, rig.sink.toByteArray());
        }
    }

    @Test(timeout = 30000)
    public void d_writeWithNewlineReachesTheSinkWithoutFlush() throws Exception {
        String text = "경고: 한글 줄\r\n다음 줄\n";
        try (Rig rig = new Rig()) {
            byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
            rig.transcoder.write(utf8, 0, utf8.length);
            assertBytes("줄바꿈이 든 write 한 번, flush() 없이", expected(text), rig.sink.toByteArray());
        }
    }

    @Test(timeout = 30000)
    public void e_writeWithoutNewlineReachesTheSinkWithoutFlush() throws Exception {
        String text = "Packing.";
        try (Rig rig = new Rig()) {
            byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
            rig.transcoder.write(utf8, 0, utf8.length);
            assertBytes("줄바꿈 없는 write 한 번, flush() 없이", expected(text), rig.sink.toByteArray());
        }
    }
}
