package com.ownProject.rigflow.editor.i18n;

import java.io.BufferedReader;
import java.io.IOException;

/**
 * Reader for fonts/font-noto-&lt;size&gt;.kern.txt.
 *
 * <pre>
 * [default]
 * A T-1 V-1 W-1
 * [ja, ko]
 * ...
 * </pre>
 *
 * A section header lists the UI languages it applies to. Each line holds a first glyph followed by
 * entries made of a second glyph and a signed pixel offset. Glyphs written as {@code \}{@code uXXXX}
 * are code points (used for space, backslash, "#", "[" and non-printable characters).
 * Lines starting with {@code #} are comments.
 */
public final class KerningFile {
    public interface PairConsumer {
        void kerning(char first, char second, int amount);
    }

    private KerningFile() {
    }

    /** Reads the pairs of the section that lists {@code language} (for example "default", "ja" or "sc"). */
    public static void read(BufferedReader reader, String language, PairConsumer consumer) throws IOException {
        boolean inSection = false;
        int lineNumber = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            ++lineNumber;
            if (line.length() == 0 || line.charAt(0) == '#') {
                continue;
            }
            if (line.charAt(0) == '[') {
                inSection = false;
                for (String name : line.substring(1, line.lastIndexOf(']')).split(",")) {
                    if (name.trim().equals(language)) {
                        inSection = true;
                    }
                }
                continue;
            }
            if (!inSection) {
                continue;
            }
            try {
                int[] position = new int[1];
                char first = readGlyph(line, position);
                while (position[0] < line.length()) {
                    if (line.charAt(position[0]) != ' ') {
                        throw new IOException("expected a space");
                    }
                    ++position[0];
                    char second = readGlyph(line, position);
                    int end = line.indexOf(' ', position[0]);
                    if (end == -1) {
                        end = line.length();
                    }
                    consumer.kerning(first, second, Integer.parseInt(line.substring(position[0], end)));
                    position[0] = end;
                }
            }
            catch (RuntimeException ex) {
                throw new IOException("Invalid kerning line " + lineNumber + ": " + line, ex);
            }
        }
    }

    private static char readGlyph(String line, int[] position) {
        int i = position[0];
        if (line.charAt(i) == '\\' && i + 5 < line.length() && line.charAt(i + 1) == 'u') {
            position[0] = i + 6;
            return (char)Integer.parseInt(line.substring(i + 2, i + 6), 16);
        }
        position[0] = i + 1;
        return line.charAt(i);
    }
}
