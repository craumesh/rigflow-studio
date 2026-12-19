package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.i18n.Localization;

/** Localization string lookup, formatting, and enum-name translation helpers. */
public final class EditorLocalization {
    private EditorLocalization() {
    }

    public static String localize(String key) {
        return EditorGlobals.localization == null ? stripLocalizationHint(key) : EditorGlobals.localization.translate(key);
    }

    public static String localizeFormat(String key, Object ... args) {
        if (EditorGlobals.localization == null) {
            return Localization.format(stripLocalizationHint(key), args);
        }
        return Localization.format(EditorGlobals.localization.translate(key), args);
    }

    public static String localizeName(String key) {
        return EditorGlobals.localization == null ? stripLocalizationHint(key) : EditorGlobals.localization.translate(key);
    }

    public static String localizeTooltip(String key) {
        return EditorGlobals.localization == null ? stripLocalizationHint(key) : EditorGlobals.localization.translate(key);
    }

    static String stripLocalizationHint(String key) {
        int hashIndex = key.indexOf('#');
        if (hashIndex == -1) {
            return key;
        }
        return key.substring(0, hashIndex);
    }

    public static Array<String> localizeEnumNames(Enum<?>[] values) {
        Array<String> names = new Array<>(values.length);
        for (Enum<?> value : values) {
            names.add(localizeName(value.toString()));
        }
        return names;
    }
}
