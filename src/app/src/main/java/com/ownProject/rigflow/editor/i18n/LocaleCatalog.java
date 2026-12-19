package com.ownProject.rigflow.editor.i18n;

import com.badlogic.gdx.utils.Array;
import java.util.Locale;

/**
 * Single source of truth for all supported RigFlow locales, ISO codes, native display names,
 * CJK font hints, documentation prefixes, and JSON bundle paths under resources/locales/.
 */
public enum LocaleCatalog {
    GERMAN("German", "de", "Deutsch", "de.", false),
    ENGLISH("English", "en", "English", "", false),
    SPANISH("Spanish", "es", "Español", "es.", false),
    FRENCH("French", "fr", "Français", "fr.", false),
    CROATIAN("Croatian", "hr", "Hrvatski", "hr.", false),
    ITALIAN("Italian", "it", "Italiano", "it.", false),
    PORTUGUESE("Portuguese", "pt", "Português", "pt.", false),
    RUSSIAN("Russian", "ru", "Русский", "ru.", false),
    TURKISH("Turkish", "tr", "Türkçe", "tr.", false),
    KOREAN("Korean", "ko", "한국어", "ko.", true),
    CHINESE_SIMPLIFIED("Chinese Simplified", "zh_hans", "中文 (简体)", "zh.", true),
    CHINESE_TRADITIONAL("Chinese Traditional", "zh_hant", "中文 (繁體)", "zh.", true),
    JAPANESE("Japanese", "ja", "日本語", "ja.", true);

    public final String id;
    public final String code;
    public final String nativeName;
    public final String docPrefix;
    public final boolean cjk;

    private LocaleCatalog(String id, String code, String nativeName, String docPrefix, boolean cjk) {
        this.id = id;
        this.code = code;
        this.nativeName = nativeName;
        this.docPrefix = docPrefix;
        this.cjk = cjk;
    }

    public String bundleResourcePath() {
        return "locales/" + this.code + ".json";
    }

    public static LocaleCatalog fromId(String id) {
        if (id == null) {
            return ENGLISH;
        }
        if (id.equalsIgnoreCase("Chinese")) {
            return CHINESE_SIMPLIFIED;
        }
        for (LocaleCatalog entry : values()) {
            if (entry.id.equalsIgnoreCase(id) || entry.code.equalsIgnoreCase(id)) {
                return entry;
            }
        }
        return ENGLISH;
    }

    public static boolean isCjkId(String id) {
        return fromId(id).cjk;
    }

    public static Array<String> allIds() {
        LocaleCatalog[] all = values();
        Array<String> result = new Array<>(all.length);
        for (LocaleCatalog entry : all) {
            result.add(entry.id);
        }
        return result;
    }

    public static Array<String> allCodes() {
        LocaleCatalog[] all = values();
        Array<String> result = new Array<>(all.length);
        for (LocaleCatalog entry : all) {
            result.add(entry.code);
        }
        return result;
    }

    public static Array<String> allNativeNames() {
        LocaleCatalog[] all = values();
        Array<String> result = new Array<>(all.length);
        for (LocaleCatalog entry : all) {
            result.add(entry.nativeName);
        }
        return result;
    }

    public static LocaleCatalog detectSystemLocale() {
        String[] candidates = new String[] {
            System.getProperty("user.language.format"),
            safeIso3Language(Locale.Category.FORMAT),
            System.getProperty("user.language"),
            safeIso3Language(Locale.Category.DISPLAY),
            safeIso3Language(null),
            safeLang(Locale.Category.FORMAT),
            safeLang(Locale.Category.DISPLAY),
            safeLang(null)
        };
        for (String lang : candidates) {
            LocaleCatalog matched = matchLanguageTag(lang);
            if (matched != null) {
                return matched;
            }
        }
        return ENGLISH;
    }

    private static String safeIso3Language(Locale.Category category) {
        try {
            return category == null ? Locale.getDefault().getISO3Language() : Locale.getDefault(category).getISO3Language();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String safeLang(Locale.Category category) {
        try {
            return category == null ? Locale.getDefault().getLanguage() : Locale.getDefault(category).getLanguage();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static LocaleCatalog matchLanguageTag(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String tag = raw.contains("-") ? raw.split("-")[0] : raw;
        if (tag.equalsIgnoreCase("chi") || tag.equalsIgnoreCase("zho") || tag.equalsIgnoreCase("zh")) {
            return isSimplifiedChineseCountry() ? CHINESE_SIMPLIFIED : CHINESE_TRADITIONAL;
        }
        if (tag.equalsIgnoreCase("jpn") || tag.equalsIgnoreCase("ja")) return JAPANESE;
        if (tag.equalsIgnoreCase("kor") || tag.equalsIgnoreCase("ko")) return KOREAN;
        if (tag.equalsIgnoreCase("rus") || tag.equalsIgnoreCase("ru")) return RUSSIAN;
        if (tag.equalsIgnoreCase("ger") || tag.equalsIgnoreCase("deu") || tag.equalsIgnoreCase("de")) return GERMAN;
        if (tag.equalsIgnoreCase("fra") || tag.equalsIgnoreCase("fre") || tag.equalsIgnoreCase("fr")) return FRENCH;
        if (tag.equalsIgnoreCase("spa") || tag.equalsIgnoreCase("es")) return SPANISH;
        if (tag.equalsIgnoreCase("por") || tag.equalsIgnoreCase("pt")) return PORTUGUESE;
        if (tag.equalsIgnoreCase("ita") || tag.equalsIgnoreCase("it")) return ITALIAN;
        if (tag.equalsIgnoreCase("hrv") || tag.equalsIgnoreCase("hr")) return CROATIAN;
        if (tag.equalsIgnoreCase("tur") || tag.equalsIgnoreCase("tr")) return TURKISH;
        return null;
    }

    private static boolean isSimplifiedChineseCountry() {
        String[] countries = new String[] {
            System.getProperty("user.country.format"),
            safeCountry(Locale.Category.FORMAT, true),
            System.getProperty("user.country"),
            safeCountry(Locale.Category.DISPLAY, true),
            safeCountry(null, true),
            safeCountry(Locale.Category.FORMAT, false),
            safeCountry(Locale.Category.DISPLAY, false),
            safeCountry(null, false)
        };
        for (String country : countries) {
            if (country != null && (country.equalsIgnoreCase("CN") || country.equalsIgnoreCase("CHN")
                || country.equalsIgnoreCase("SG") || country.equalsIgnoreCase("SGP"))) {
                return true;
            }
        }
        return false;
    }

    private static String safeCountry(Locale.Category category, boolean iso3) {
        try {
            Locale locale = category == null ? Locale.getDefault() : Locale.getDefault(category);
            return iso3 ? locale.getISO3Country() : locale.getCountry();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
