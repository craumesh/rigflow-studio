package com.ownProject.rigflow.editor.app;

import com.ownProject.rigflow.test.Test;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Numbers that go into file names and file contents must be ASCII whatever the default locale is. Since JDK 9 the CLDR
 * locale data gives Arabic-Indic digits for ar-EG (and other separators for fr, de, ...), so String.format and
 * DecimalFormat without an explicit locale change what the editor writes.
 */
public class LocaleRootTest {
    /** Runs the action with the default locale (all categories) set to the given one and puts the old values back. */
    private static void withDefaultLocale(Locale locale, Runnable action) {
        Locale previousDefault = Locale.getDefault();
        Locale previousFormat = Locale.getDefault(Locale.Category.FORMAT);
        Locale previousDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        try {
            Locale.setDefault(locale);
            action.run();
        } finally {
            Locale.setDefault(previousDefault);
            Locale.setDefault(Locale.Category.FORMAT, previousFormat);
            Locale.setDefault(Locale.Category.DISPLAY, previousDisplay);
        }
    }

    private static void assertAscii(String what, String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            assertTrue(what + ": 인덱스 " + i + "의 문자 U+" + String.format(Locale.ROOT, "%04X", (int)c) + "가 ASCII(0x20~0x7E)가 아님: \"" + text + "\"",
                    c >= 0x20 && c <= 0x7E);
        }
    }

    /** zeroPad names the numbered files (animation frames, ...); the digits must not follow the default locale. */
    @Test(timeout = 60000)
    public void zeroPadIsAsciiInAnyDefaultLocale() {
        for (String tag : new String[] {"ar-EG", "fr-FR"}) {
            withDefaultLocale(Locale.forLanguageTag(tag), () -> {
                String padded = EditorGlobals.zeroPad(7, 100);
                assertEquals("기본 로케일 " + tag + "에서 zeroPad(7, 100)", "007", padded);
                assertAscii("기본 로케일 " + tag + "에서 zeroPad(7, 100)", padded);
            });
        }
    }

    /** The thousands format is built from a locale given to it; it must not depend on the default locale. */
    @Test(timeout = 60000)
    public void thousandsFormatIsAsciiForEveryLocale() {
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("ko-KR", "12,345");
        expected.put("en-US", "12,345");
        expected.put("de-DE", "12.345");
        expected.put("fr-FR", "12 345"); // U+0020, not U+00A0 or U+202F
        expected.put("ar-EG", "12,345");
        // de-CH: the product rule is that an ASCII grouping separator stays as it is and a non-ASCII one becomes ','.
        // The CLDR data differs by JDK: U+2019 in JDK 25.0.5.1 (gives ","), U+0027 in JDK 26.0.2.1 (stays "'").
        char deChGrouping = java.text.DecimalFormatSymbols.getInstance(Locale.forLanguageTag("de-CH")).getGroupingSeparator();
        if (deChGrouping == '’') expected.put("de-CH", "12,345");
        else if (deChGrouping == '\'') expected.put("de-CH", "12'345");
        else fail("예상하지 못한 CLDR 자료: U+" + String.format(Locale.ROOT, "%04X", (int)deChGrouping) + " (de-CH의 천 단위 구분자)");
        expected.put("fa-IR", "12,345");
        // ar-EG and fa-IR must keep testing the replacement branch: their own separator is not ASCII (U+066C in both JDKs).
        for (String tag : new String[] {"ar-EG", "fa-IR"}) {
            char grouping = java.text.DecimalFormatSymbols.getInstance(Locale.forLanguageTag(tag)).getGroupingSeparator();
            assertTrue(tag + "의 천 단위 구분자가 ASCII가 아니어야 치환 분기를 검증함: U+" + String.format(Locale.ROOT, "%04X", (int)grouping),
                    grouping > '~');
        }
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            String formatted = EditorGlobals.newThousandsFormat(Locale.forLanguageTag(entry.getKey())).format(12345);
            assertEquals("newThousandsFormat(" + entry.getKey() + ").format(12345)", entry.getValue(), formatted);
            assertAscii("newThousandsFormat(" + entry.getKey() + ").format(12345)", formatted);
        }
    }
}
