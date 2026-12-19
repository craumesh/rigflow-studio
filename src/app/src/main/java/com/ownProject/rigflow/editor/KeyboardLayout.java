package com.ownProject.rigflow.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.StreamUtils;
import java.io.BufferedReader;
import java.io.IOException;

public enum KeyboardLayout {
    azertyFrench("AZERTY (French)"),
    dvorakUS("Dvorak (US)"),
    qwerty("QWERTY (US)"),
    qwertzGerman("QWERTZ (German)"),
    qwertzRussian("QWERTZ (Russian)");

    /** QWERTY key name -> key name at the same position on this layout. */
    public final ObjectMap<String, String> primaryMap = new ObjectMap<>(128);
    /** Layout key name -> QWERTY key name. */
    private ObjectMap<String, String> secondaryMap = new ObjectMap<>(128);
    private String itemName;

    private KeyboardLayout(String displayName) {
        this.itemName = displayName;
    }

    public final String toQwertyKey(String layoutKey) {
        return this.secondaryMap.get(layoutKey, layoutKey);
    }

    public final String toString() {
        return this.itemName;
    }

    /**
     * Loads every layout from one file. Each {@code [layoutName]} section lists
     * {@code QWERTY_KEY = LAYOUT_KEY} pairs; keys that are not listed are the same as on QWERTY.
     * Blank lines and lines starting with {@code #} are ignored.
     */
    public static void loadLayouts(String fileName) throws IOException {
        for (KeyboardLayout layout : values()) {
            layout.primaryMap.clear();
            layout.secondaryMap.clear();
        }
        BufferedReader reader = Gdx.files.internal(fileName).reader(1024, "UTF-8");
        try {
            KeyboardLayout layout = null;
            int lineNumber = 0;
            String line;
            while ((line = reader.readLine()) != null) {
                ++lineNumber;
                line = line.trim();
                if (line.length() == 0 || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("[") && line.endsWith("]")) {
                    layout = KeyboardLayout.valueOf(line.substring(1, line.length() - 1).trim());
                    continue;
                }
                int equals = line.indexOf('=');
                if (layout == null || equals == -1) {
                    throw new IOException(fileName + ":" + lineNumber + ": expected 'QWERTY_KEY = LAYOUT_KEY' inside a [layout] section: " + line);
                }
                String qwertyKey = line.substring(0, equals).trim();
                String layoutKey = line.substring(equals + 1).trim();
                layout.primaryMap.put(qwertyKey, layoutKey);
                layout.secondaryMap.put(layoutKey, qwertyKey);
            }
        }
        finally {
            StreamUtils.closeQuietly(reader);
        }
    }
}
