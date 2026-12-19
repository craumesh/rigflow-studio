package org.rigflow.editor.hotkey;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.test.Test;
import org.rigflow.test.TestRunner;
import org.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.rigflow.test.Assert.*;

/**
 * HotkeyManager.readHotkeyText reads a hotkeys file as UTF-8 and, when the bytes are not valid UTF-8 (legacy files saved
 * the file in the system charset, MS949 on a Korean Windows), as native.encoding. It is package-private, so this test sits
 * in the same package.
 */
public class HotkeyCharsetTest {
    private static final String KOREAN = "가";
    private static final String KOREAN_LINE = "A: '" + KOREAN + "'";

    @Test(timeout = 30000)
    public void utf8FileIsReadAsUtf8() throws Exception {
        assertEquals("a hotkeys file in UTF-8", KOREAN_LINE, read(KOREAN_LINE.getBytes(StandardCharsets.UTF_8)));
    }

    @Test(timeout = 30000)
    public void asciiFileIsReadUnchanged() throws Exception {
        assertEquals("a hotkeys file with ASCII only", "A: 'x'", read("A: 'x'".getBytes(StandardCharsets.US_ASCII)));
    }

    /** A file that is not valid UTF-8 (native.encoding bytes of a non-ASCII character) is read with native.encoding. */
    @Test(timeout = 30000)
    public void nativeEncodingFileIsReadAsNativeEncoding() throws Exception {
        String nativeName = System.getProperty("native.encoding");
        assertNotNull("native.encoding 시스템 속성이 없음(Java 18 이후의 JVM에는 늘 있다)", nativeName);
        Charset nativeCharset = Charset.forName(nativeName);
        char sample = 0;
        for (char c : new char[]{'가', 'é', 'ü', 'ñ'}) {
            if (nativeCharset.newEncoder().canEncode(c)) {
                sample = c;
                break;
            }
        }
        if (sample == 0) {
            throw new TestRunner.SkipException("native.encoding " + nativeName + " 이 비-ASCII 문자를 인코딩하지 못함(전제 a 깨짐)");
        }
        String sampleLine = "A: '" + sample + "'";
        byte[] bytes = sampleLine.getBytes(nativeCharset);
        boolean utf8 = true;
        try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes));
        } catch (CharacterCodingException e) {
            utf8 = false;
        }
        if (utf8) {
            throw new TestRunner.SkipException("native.encoding " + nativeName + " 의 '" + sample + "' 바이트가 유효한 UTF-8임(전제 b 깨짐): 대체 경로를 탈 수 없음");
        }
        assertEquals("a hotkeys file in native.encoding " + nativeName, sampleLine, read(bytes));
    }

    private static String read(byte[] bytes) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-hotkey-charset");
        try {
            File file = new File(dir, "hotkeys.txt");
            Files.write(file.toPath(), bytes);
            return HotkeyManager.readHotkeyText(new FileHandle(file));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }
}
