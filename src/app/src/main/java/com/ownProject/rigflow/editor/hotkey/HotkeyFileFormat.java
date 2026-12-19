package com.ownProject.rigflow.editor.hotkey;

import java.util.ArrayList;
import java.util.List;

/**
 * Text format of hotkeys.txt.
 *
 * <pre>
 * [Section]
 * Action Name: ctrl + shift + Z, ctrl + Y
 * Unmapped Action:
 * </pre>
 *
 * One line per action; several keys are separated by commas. A key is any number of modifiers
 * (ctrl/cmd, shift, alt/opt) joined with "+" and followed by a QWERTY key name or a quoted
 * character such as {@code ','}. Lines starting with {@code #} are comments.
 *
 * The previous format ({@code --- Section ---} headers, one key per line, the same action
 * repeated on several lines) is still read.
 */
public final class HotkeyFileFormat {
    public static final String[] HEADER = {
        "# Rigflow hotkeys",
        "#",
        "# One action per line:  Action Name: key, key, ...",
        "# A key is optional modifiers joined with \"+\" (ctrl or cmd, shift, alt or opt) followed by",
        "# a QWERTY key name (A, F1, DELETE, NUM_1, LEFT_BRACKET, ...) or a quoted character such as ','.",
        "# Keys are named by their position on a QWERTY (US) keyboard; the keyboard layout chosen in",
        "# Settings translates them. Leave the right side empty to unmap an action.",
        "# Lines starting with # are comments. Missing actions are added back with their defaults.",
    };

    private HotkeyFileFormat() {
    }

    public static boolean isSkipped(String trimmedLine) {
        return trimmedLine.length() == 0 || trimmedLine.charAt(0) == '#';
    }

    /** Returns the section name if the line is a section header ({@code [Name]} or legacy {@code --- Name ---}), else null. */
    public static String sectionName(String trimmedLine) {
        if (trimmedLine.startsWith("[") && trimmedLine.endsWith("]")) {
            return trimmedLine.substring(1, trimmedLine.length() - 1).trim();
        }
        if (trimmedLine.startsWith("---")) {
            return trimmedLine.replaceAll("---", "").trim();
        }
        return null;
    }

    public static String formatSection(String name) {
        return "[" + name + "]";
    }

    /** Splits "Action: keys" at the first colon. Returns {action, keys}; keys is "" when there is no colon. */
    public static String[] splitAction(String trimmedLine) {
        int colon = trimmedLine.indexOf(':');
        if (colon == -1) {
            return new String[]{trimmedLine, ""};
        }
        return new String[]{trimmedLine.substring(0, colon).trim(), trimmedLine.substring(colon + 1).trim()};
    }

    /** Splits the key list at commas that are not inside a quoted character. Empty entries are dropped. */
    public static List<String> splitKeys(String keys) {
        return split(keys, ',');
    }

    /** Splits one key into modifier and key tokens at "+" signs that are not inside a quoted character. */
    public static List<String> splitKeyParts(String key) {
        return split(key, '+');
    }

    private static List<String> split(String text, char separator) {
        List<String> parts = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        for (int i = 0, n = text.length(); i < n; ++i) {
            char c = text.charAt(i);
            if (c == '\'' && i + 2 < n && text.charAt(i + 2) == '\'') {
                current.append(text, i, i + 3);
                i += 2;
                continue;
            }
            if (c == separator) {
                add(parts, current);
                continue;
            }
            current.append(c);
        }
        add(parts, current);
        return parts;
    }

    private static void add(List<String> parts, StringBuilder current) {
        String part = current.toString().trim();
        if (part.length() > 0) {
            parts.add(part);
        }
        current.setLength(0);
    }

    /** Builds "Action: key, key" (or "Action:" when there are no keys). */
    public static String formatLine(String action, List<String> keys) {
        StringBuilder line = new StringBuilder(action).append(':');
        for (int i = 0; i < keys.size(); ++i) {
            line.append(i == 0 ? " " : ", ").append(keys.get(i));
        }
        return line.toString();
    }

    /** True for files written in the previous format, which are backed up before being rewritten. */
    public static boolean isLegacy(String content) {
        for (String line : content.split("\n")) {
            if (line.trim().startsWith("---")) {
                return true;
            }
        }
        return false;
    }
}
