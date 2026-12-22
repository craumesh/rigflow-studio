package org.rigflow.editor.puppet;

import java.util.Locale;
import java.util.Set;

/** Reads the layer names artists use, in English and Korean. */
public final class LayerNames {
    private static final Set<String> SIDE_MARKS = Set.of("l", "r", "left", "right", "왼", "왼쪽", "오른", "오른쪽", "좌", "우", "좌측", "우측");

    private LayerNames() {
    }

    /**
     * True when the name has {@code word} as a whole word, with or without a side mark stuck to it: "ear", "ear_L",
     * "왼쪽귀", and "귀 2" have an ear, "beard" and "귀걸이" do not.
     */
    public static boolean containsWord(String name, String word) {
        if (name == null) return false;
        for (String token : tokens(name)) {
            if (token.equals(word)) return true;
            for (String mark : SIDE_MARKS) {
                if (token.length() == word.length() + mark.length()
                        && (token.equals(mark + word) || token.equals(word + mark))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** True for a left mark: "left", "_L", "왼쪽", "좌". */
    public static boolean isLeft(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("left") || n.contains("왼") || n.contains("좌")) return true;
        for (String token : tokens(name)) {
            if (token.equals("l")) return true;
        }
        return false;
    }

    private static String[] tokens(String name) {
        return name.toLowerCase(Locale.ROOT).split("[^\\p{L}]+");
    }
}
