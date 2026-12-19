package com.ownProject.rigflow.editor.i18n;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.OrderedMap;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Structured JSON-backed localization bundle loader (resources/locales/<code>.json).
 *
 * A bundle has a "strings" and a "tooltips" object. Each maps the English text used in the code to its
 * translation, grouped by UI area ("common", "export", "mesh", ...); the grouping is for readers only and
 * every key must be unique across the whole file. Language metadata lives in {@link LocaleCatalog}.
 */
public final class Localization {
    public static final String SYSTEM_LANGUAGE_ID = LocaleCatalog.detectSystemLocale().id;
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("%([1-9])");

    private final ObjectMap<String, String> stringsMap;
    private final ObjectMap<String, String> tooltipsMap;

    public Localization(FileHandle jsonBundle, boolean preserveOrder) throws IOException {
        this.stringsMap = preserveOrder ? new OrderedMap<String, String>(1024) : new ObjectMap<String, String>(1024);
        this.tooltipsMap = preserveOrder ? new OrderedMap<String, String>(512) : new ObjectMap<String, String>(512);
        this.loadJsonBundle(jsonBundle);
    }

    public static Localization loadForLanguageId(String languageId) throws IOException {
        LocaleCatalog entry = LocaleCatalog.fromId(languageId);
        if (entry == LocaleCatalog.ENGLISH) {
            return null;
        }
        return new Localization(Gdx.files.internal(entry.bundleResourcePath()), false);
    }

    private void loadJsonBundle(FileHandle bundleFile) throws IOException {
        JsonValue root = new JsonReader().parse(bundleFile);
        if (root == null) {
            throw new IOException("Empty locale bundle: " + bundleFile);
        }
        readSection(root.get("strings"), this.stringsMap);
        readSection(root.get("tooltips"), this.tooltipsMap);
    }

    /** Reads "English": "translation" pairs; nested objects (UI-area groups such as "export") are read recursively. */
    private static void readSection(JsonValue section, ObjectMap<String, String> target) {
        if (section == null) {
            return;
        }
        for (JsonValue entry = section.child; entry != null; entry = entry.next) {
            if (entry.isObject()) {
                readSection(entry, target);
                continue;
            }
            String key = entry.name;
            String value = entry.asString();
            if (key != null && value != null && !value.isEmpty()) {
                target.put(key, value);
            }
        }
    }

    public String translate(String source) {
        if (source == null || source.isEmpty()) {
            return "";
        }
        String suffix = "";
        if (source.charAt(source.length() - 1) == ':') {
            suffix = ":";
        } else if (source.endsWith(": ")) {
            suffix = ": ";
        } else if (source.endsWith("...")) {
            suffix = "...";
        }
        String lookupKey = suffix.isEmpty() ? source : source.substring(0, source.length() - suffix.length());
        String translated = this.stringsMap.get(lookupKey);
        if (translated == null) {
            translated = this.tooltipsMap.get(lookupKey);
        }
        if (translated == null || translated.isEmpty()) {
            return lookupKey + suffix;
        }
        return translated + suffix;
    }

    public static String format(String template, Object... args) {
        StringBuilder out = new StringBuilder(template.length() + 32);
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        int cursor = 0;
        while (matcher.find(cursor)) {
            int start = matcher.start();
            out.append(template, cursor, start);
            out.append(args[matcher.group(1).charAt(0) - '1']);
            cursor = start + 2;
        }
        out.append(template, cursor, template.length());
        return out.toString();
    }

    public static String getNativeName(String languageId) {
        return LocaleCatalog.fromId(languageId).nativeName;
    }

}
