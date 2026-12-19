package com.ownProject.rigflow.editor.hotkey;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.ownProject.rigflow.editor.KeyboardLayout;
import com.ownProject.rigflow.editor.hotkey.HotkeyProbe.Round;
import com.ownProject.rigflow.test.Headless;
import com.ownProject.rigflow.test.TempHome;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * With a keyboard layout other than QWERTY, HotkeyManager reads the QWERTY key
 * names of hotkeys.txt through the layout map and writes them back with a key name it cannot translate back ("Left bracket" is
 * not "LEFT_BRACKET" in the reverse map), so every start moves the keys of the file by one more step.
 * <p>
 * The wanted behavior is not that the file text stays what it was (the layout data has two QWERTY keys that lead to GRAVE on
 * AZERTY, so APOSTROPHE is written back as SLASH once), but that restarting keeps what the user gets:
 * <ul>
 * <li>no error is found while reading;</li>
 * <li>the key codes of all bindings are those of the first start, at every later start;</li>
 * <li>from the second start on, hotkeys.txt does not change.</li>
 * </ul>
 * Scenes, each started three times over the same user.home, for AZERTY (French), Dvorak (US) and QWERTZ (German), one test per
 * layout and scene: (a) hotkeys.txt is a copy of the default file; (b) there is no hotkeys.txt (the defaults are written first). The
 * default file names every key by its QWERTY position, so in (b) the key code of every binding is the key of the default file named
 * through the layout map (the test reads input/keyboard-layouts.txt itself and works the key codes out), the file written at the first
 * start has the key names of the default file, and the {@code KEYMAP} lines print the key codes of the first start. Those are compared
 * with the lines this code in the baseline fixture (resources/fixtures/userdata/keyboard-layout-baseline-lines.txt), for the bindings both have: they may
 * differ only where the default file names the key with one letter. (c) a file that binds one action to one QWERTY key, for every QWERTY
 * key in input/keyboard-layouts.txt (only that action is looked at, see {@link #checkOneKey}). QWERTZ (Russian), whose section in the
 * layout file is empty (the same keys as QWERTY), is the held-back scene (d). (e) QWERTY keeps the key names of the default file as key
 * codes. (f) The layout data is checked on its own: the key codes of all names it uses go through the map as a function and one to one
 * (AZERTY has one pair, APOSTROPHE and SLASH, which both lead to GRAVE); the same check on the baseline layout fixture is
 * printed as {@code KEYMAP-DATA before}. Every scene runs with user.home on a temporary folder.
 */
public class KeyboardLayoutStabilityTest {
    private static final int STARTS = 3;
    private static final String ACTION = "Visibility";
    private static final String BEFORE_FIX_LINES = "/fixtures/userdata/keyboard-layout-baseline-lines.txt";
    private static final String BEFORE_FIX_DATA = "/fixtures/userdata/keyboard-layouts-baseline.txt";

    private static byte[] defaultHotkeys() {
        return Gdx.files.internal("input/hotkeys.txt").readBytes();
    }

    private static String where(KeyboardLayout layout, int start) {
        return layout + " start " + (start + 1);
    }

    /**
     * Errors of the start (none is allowed), key codes against the first start, and (from the third start on) the file against the
     * previous one.
     */
    private static void checkStarts(List<String> violations, String what, KeyboardLayout layout, List<Round> rounds) {
        for (int i = 0; i < rounds.size(); i++) {
            Round round = rounds.get(i);
            if (!round.errors.isEmpty()) violations.add(what + " " + where(layout, i) + ": " + round.errors.size() + " errors while reading hotkeys.txt: " + round.errors);
            if (i > 0) {
                String keyDiff = HotkeyProbe.diff(rounds.get(0).keys, round.keys);
                if (!keyDiff.isEmpty()) violations.add(what + " " + where(layout, i) + ": key codes differ from the first start: " + keyDiff);
            }
            if (i > 1 && !Arrays.equals(rounds.get(i - 1).file, round.file)) {
                violations.add(what + " " + where(layout, i) + ": hotkeys.txt changed since the previous start");
            }
        }
    }

    private static void assertNoViolations(String message, List<String> violations) {
        if (!violations.isEmpty()) {
            int shown = Math.min(violations.size(), 12);
            fail(message + ": " + violations.size() + " problems:\n  " + String.join("\n  ", violations.subList(0, shown))
                    + (violations.size() > shown ? "\n  ... " + (violations.size() - shown) + " more" : ""));
        }
    }

    // ------------------------------------------------------------------ what the test works out itself: key names and key codes

    /** One key of a hotkeys file: the action, the modifiers and the key as it is written ({@code name} is null for an unmapped action). */
    private static final class Entry {
        final String action;
        final boolean ctrl, shift, alt;
        final String name;

        Entry(String action, boolean ctrl, boolean shift, boolean alt, String name) {
            this.action = action;
            this.ctrl = ctrl;
            this.shift = shift;
            this.alt = alt;
            this.name = name;
        }

        boolean isQuoted() {
            return name != null && name.startsWith("'");
        }

        boolean isOneLetterName() {
            return name != null && !isQuoted() && name.length() == 1;
        }

        /** The modifiers and the key name as hotkeys.txt writes them, upper case. */
        String keyText() {
            if (name == null) return "";
            return ((ctrl ? "ctrl+" : "") + (shift ? "shift+" : "") + (alt ? "alt+" : "") + name).toUpperCase(Locale.ROOT);
        }
    }

    private static List<Entry> parseHotkeyText(String text) {
        List<Entry> entries = new ArrayList<>();
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (HotkeyFileFormat.isSkipped(line) || HotkeyFileFormat.sectionName(line) != null) continue;
            String[] actionAndKeys = HotkeyFileFormat.splitAction(line);
            List<String> keys = HotkeyFileFormat.splitKeys(actionAndKeys[1]);
            if (keys.isEmpty()) entries.add(new Entry(actionAndKeys[0], false, false, false, null));
            for (String key : keys) {
                List<String> parts = HotkeyFileFormat.splitKeyParts(key);
                boolean ctrl = false, shift = false, alt = false;
                for (int i = 0; i < parts.size() - 1; i++) {
                    String modifier = parts.get(i).toUpperCase(Locale.ROOT);
                    if (modifier.equals("CTRL") || modifier.equals("CMD")) ctrl = true;
                    else if (modifier.equals("SHIFT")) shift = true;
                    else if (modifier.equals("ALT") || modifier.equals("OPT")) alt = true;
                    else fail("unknown modifier " + modifier + " in " + line);
                }
                entries.add(new Entry(actionAndKeys[0], ctrl, shift, alt, parts.get(parts.size() - 1)));
            }
        }
        return entries;
    }

    private static Map<String, List<Entry>> byAction(List<Entry> entries) {
        Map<String, List<Entry>> result = new LinkedHashMap<>();
        for (Entry entry : entries) result.computeIfAbsent(entry.action, k -> new ArrayList<>()).add(entry);
        return result;
    }

    /** The key code a name gets in HotkeyManager.parseKey: upper case, DELETE is FORWARD_DEL, a digit is NUM_n, then a constant of Keys. Null when there is none. */
    private static Integer keyCode(String name) {
        String keyName = name.toUpperCase(Locale.ROOT);
        if (keyName.equals("DELETE")) keyName = "FORWARD_DEL";
        if (keyName.length() == 1 && keyName.charAt(0) >= '0' && keyName.charAt(0) <= '9') keyName = "NUM_" + keyName;
        try {
            return (Integer)Keys.class.getField(keyName).get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** The sections of a keyboard-layouts file: section name to (QWERTY key name to layout key name). */
    private static Map<String, Map<String, String>> readLayoutMaps(String text) {
        Map<String, Map<String, String>> maps = new LinkedHashMap<>();
        Map<String, String> current = null;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("[") && line.endsWith("]")) {
                current = new LinkedHashMap<>();
                maps.put(line.substring(1, line.length() - 1).trim(), current);
                continue;
            }
            int equals = line.indexOf('=');
            assertTrue("a line of the layout data inside a section: " + line, current != null && equals != -1);
            current.put(line.substring(0, equals).trim(), line.substring(equals + 1).trim());
        }
        return maps;
    }

    private static String workTreeLayoutText() {
        Headless.files();
        return Gdx.files.internal("input/keyboard-layouts.txt").readString("UTF-8");
    }

    private static Map<String, String> layoutMap(KeyboardLayout layout) {
        Map<String, String> map = readLayoutMaps(workTreeLayoutText()).get(layout.name());
        return map == null ? new HashMap<>() : map;
    }

    /** The text HotkeyProbe.describe gives a binding that has this key of the default file under this layout map. */
    private static String expectedKey(Entry entry, Map<String, String> map) {
        StringBuilder text = new StringBuilder(entry.action).append('=');
        if (entry.name == null) return text.append('-').toString();
        if (entry.ctrl) text.append("ctrl+");
        if (entry.shift) text.append("shift+");
        if (entry.alt) text.append("alt+");
        if (entry.isQuoted()) {
            assertEquals("a quoted key of the default file is one character: " + entry.name, 3, entry.name.length());
            return text.append('\'').append(Character.toUpperCase(entry.name.charAt(1))).append('\'').toString();
        }
        String layoutName = map.getOrDefault(entry.name, entry.name);
        Integer code = keyCode(layoutName);
        assertNotNull("a key code for " + layoutName + " (the default file names " + entry.name + " for " + entry.action + ")", code);
        return text.append(code).toString();
    }

    private static List<String> expectedKeys(List<Entry> defaults, Map<String, String> map) {
        List<String> keys = new ArrayList<>();
        for (Entry entry : defaults) keys.add(expectedKey(entry, map));
        Collections.sort(keys);
        return keys;
    }

    /** Per action the keys (modifiers and key name) that a hotkeys file lists, in the order of the file. */
    private static Map<String, List<String>> keyTextsByAction(byte[] file) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Entry entry : parseHotkeyText(new String(file, StandardCharsets.UTF_8))) {
            List<String> keys = result.computeIfAbsent(entry.action, k -> new ArrayList<>());
            if (entry.name != null) keys.add(entry.keyText());
        }
        return result;
    }

    // ------------------------------------------------------------------ (a) the user's file is a copy of the defaults

    private static void userFileIsACopyOfTheDefaults(KeyboardLayout layout, List<String> violations) throws Exception {
        TempHome.run("rigflow-keymap-a", data -> {
            File file = new File(data, "hotkeys.txt");
            Files.write(file.toPath(), defaultHotkeys());
            HotkeyProbe.usePrefs(layout);
            List<Round> rounds = new ArrayList<>();
            for (int i = 0; i < STARTS; i++) rounds.add(HotkeyProbe.start(file));
            System.out.println("KEYMAP-BASELINE scene a (user file = default file) " + layout + ": errors in start 1 = " + rounds.get(0).errors.size()
                    + (rounds.get(0).errors.isEmpty() ? "" : " " + rounds.get(0).errors));
            checkStarts(violations, "a", layout, rounds);
        });
    }

    private static void sceneA(KeyboardLayout layout) throws Exception {
        List<String> violations = new ArrayList<>();
        userFileIsACopyOfTheDefaults(layout, violations);
        assertNoViolations(layout + ", hotkeys.txt = the default file, " + STARTS + " starts", violations);
    }

    @Test(timeout = 120000)
    public void a_azertyFrench_userFileCopyOfTheDefaultsKeepsItsKeys() throws Exception {
        sceneA(KeyboardLayout.azertyFrench);
    }

    @Test(timeout = 120000)
    public void a_dvorakUS_userFileCopyOfTheDefaultsKeepsItsKeys() throws Exception {
        sceneA(KeyboardLayout.dvorakUS);
    }

    @Test(timeout = 120000)
    public void a_qwertzGerman_userFileCopyOfTheDefaultsKeepsItsKeys() throws Exception {
        sceneA(KeyboardLayout.qwertzGerman);
    }

    // ------------------------------------------------------------------ (b) no user file: the defaults are written first

    /** The baseline lines for this layout: action to the texts of its bindings ("Undo=ctrl+54"). */
    private static Map<String, Set<String>> keysBeforeFix(KeyboardLayout layout) throws Exception {
        String prefix = "KEYMAP " + layout + " ";
        Map<String, Set<String>> result = new TreeMap<>();
        for (String line : new String(TestFixtures.resourceBytes(BEFORE_FIX_LINES), StandardCharsets.UTF_8).split("\\r?\\n")) {
            if (!line.startsWith(prefix)) continue;
            String binding = line.substring(prefix.length());
            result.computeIfAbsent(binding.substring(0, binding.indexOf('=')), k -> new TreeSet<>()).add(binding);
        }
        return result;
    }

    private static Map<String, Set<String>> keysByAction(List<String> bindings) {
        Map<String, Set<String>> result = new TreeMap<>();
        for (String binding : bindings) result.computeIfAbsent(binding.substring(0, binding.indexOf('=')), k -> new TreeSet<>()).add(binding);
        return result;
    }

    /**
     * Against the baseline lines, for the actions that both have: a binding may differ only when the default file names
     * a key of that action with one letter (the layout map moves it; in the baseline it was read and written back as a letter). The bindings
     * the default file names with more than one letter, and the quoted characters, are the same as before.
     */
    private static void compareWithBeforeFix(List<String> violations, KeyboardLayout layout, List<String> keys, List<Entry> defaults, Map<String, String> map) throws Exception {
        Map<String, Set<String>> before = keysBeforeFix(layout);
        Map<String, Set<String>> now = keysByAction(keys);
        Map<String, List<Entry>> defaultsByAction = byAction(defaults);
        List<String> differing = new ArrayList<>();
        int both = 0;
        for (String action : before.keySet()) {
            if (!now.containsKey(action)) continue;
            both++;
            List<Entry> entries = defaultsByAction.get(action);
            assertNotNull("the default file has the action " + action, entries);
            boolean oneLetter = false;
            for (Entry entry : entries) oneLetter |= entry.isOneLetterName();
            if (!before.get(action).equals(now.get(action))) {
                differing.add(action);
                if (!oneLetter) violations.add("b " + layout + ": " + action + " differs from the baseline (" + before.get(action) + " -> " + now.get(action) + ") and none of its default keys has a one-letter name");
            }
            for (Entry entry : entries) {
                if (entry.name == null || entry.isOneLetterName()) continue;
                String expected = expectedKey(entry, map);
                if (!before.get(action).contains(expected)) violations.add("b " + layout + ": " + action + " has the default key " + entry.keyText() + " with more than one letter, which was " + before.get(action) + " in the baseline and is now " + expected);
            }
        }
        System.out.println("KEYMAP-BASELINE scene b " + layout + " against the baseline: " + both + " actions in both, " + differing.size() + " differ: " + differing);
    }

    private static void noUserFile(KeyboardLayout layout, boolean printKeys, List<String> violations) throws Exception {
        TempHome.run("rigflow-keymap-b", data -> {
            File file = new File(data, "hotkeys.txt");
            assertFalse("no hotkeys.txt before the first start", file.exists());
            HotkeyProbe.usePrefs(layout);
            List<Round> rounds = new ArrayList<>();
            for (int i = 0; i < STARTS; i++) rounds.add(HotkeyProbe.start(file));
            System.out.println("KEYMAP-BASELINE scene b (no user file) " + layout + ": errors in start 1 = " + rounds.get(0).errors.size()
                    + (rounds.get(0).errors.isEmpty() ? "" : " " + rounds.get(0).errors));
            if (printKeys) {
                for (String key : rounds.get(0).keys) System.out.println("KEYMAP " + layout + " " + key);
            }
            checkStarts(violations, "b", layout, rounds);

            // Every key code: the key of the default file, named through the layout map.
            byte[] defaultFile = defaultHotkeys();
            List<Entry> defaults = parseHotkeyText(new String(defaultFile, StandardCharsets.UTF_8));
            Map<String, String> map = layoutMap(layout);
            String keyDiff = HotkeyProbe.diff(expectedKeys(defaults, map), rounds.get(0).keys);
            if (!keyDiff.isEmpty()) violations.add("b " + where(layout, 0) + ": key codes differ from the key names of the default file through the layout map (- expected, + found): " + keyDiff);

            // The file after the first start names the keys as the default file does, and later starts leave it as it is.
            Map<String, List<String>> defaultKeys = keyTextsByAction(defaultFile);
            Map<String, List<String>> writtenKeys = keyTextsByAction(rounds.get(0).file);
            if (!defaultKeys.equals(writtenKeys)) {
                List<String> differing = new ArrayList<>();
                for (String action : defaultKeys.keySet()) {
                    if (!defaultKeys.get(action).equals(writtenKeys.get(action))) differing.add(action + ": default " + defaultKeys.get(action) + ", written " + writtenKeys.get(action));
                }
                for (String action : writtenKeys.keySet()) if (!defaultKeys.containsKey(action)) differing.add(action + ": written, not in the default file");
                violations.add("b " + where(layout, 0) + ": the key names in hotkeys.txt are not those of the default file: " + differing.subList(0, Math.min(differing.size(), 6)) + (differing.size() > 6 ? " ... " + differing.size() + " actions" : ""));
            }
            for (int i = 1; i < rounds.size(); i++) {
                if (!Arrays.equals(rounds.get(0).file, rounds.get(i).file)) violations.add("b " + where(layout, i) + ": hotkeys.txt differs from the file after the first start");
            }

            if (layout == KeyboardLayout.azertyFrench || layout == KeyboardLayout.dvorakUS || layout == KeyboardLayout.qwertzGerman) {
                compareWithBeforeFix(violations, layout, rounds.get(0).keys, defaults, map);
            }
            if (layout == KeyboardLayout.dvorakUS) {
                // Bindings the baseline lost to a collision, and the keys of the actions that shared them (Z is SEMICOLON and V is K on Dvorak).
                Map<String, Set<String>> before = keysBeforeFix(layout);
                for (String action : new String[]{"Auto Scroll", "Scroll To Selected", "Next Skin"}) {
                    if (before.containsKey(action)) violations.add("b " + layout + ": " + action + " was not expected in the baseline: " + before.get(action));
                }
                List<String> expected = Arrays.asList(
                        "Auto Scroll=ctrl+" + Keys.Z, "Scroll To Selected=" + Keys.Z, "Next Skin=" + Keys.V,
                        "Undo=ctrl+" + Keys.SEMICOLON, "Shear Tool=" + Keys.SEMICOLON, "Translate Tool=" + Keys.K);
                for (String key : expected) {
                    if (!rounds.get(0).keys.contains(key)) violations.add("b " + where(layout, 0) + ": no binding " + key);
                }
            }
        });
    }

    private static void sceneB(KeyboardLayout layout) throws Exception {
        List<String> violations = new ArrayList<>();
        noUserFile(layout, true, violations);
        assertNoViolations(layout + ", no hotkeys.txt at the first start, " + STARTS + " starts", violations);
    }

    @Test(timeout = 120000)
    public void b_azertyFrench_firstStartWithoutAUserFileKeepsItsKeys() throws Exception {
        sceneB(KeyboardLayout.azertyFrench);
    }

    @Test(timeout = 120000)
    public void b_dvorakUS_firstStartWithoutAUserFileKeepsItsKeys() throws Exception {
        sceneB(KeyboardLayout.dvorakUS);
    }

    @Test(timeout = 120000)
    public void b_qwertzGerman_firstStartWithoutAUserFileKeepsItsKeys() throws Exception {
        sceneB(KeyboardLayout.qwertzGerman);
    }

    // ------------------------------------------------------------------ (c) one key at a time, every key of the layout map

    private static List<String> qwertyKeysOf(KeyboardLayout layout) throws Exception {
        KeyboardLayout.loadLayouts("input/keyboard-layouts.txt");
        List<String> keys = new ArrayList<>();
        for (String key : layout.primaryMap.keys()) keys.add(key);
        Collections.sort(keys);
        return keys;
    }

    /**
     * Scene (c) looks at the user's own binding only: no error that names the action, the key code of the action the same at every
     * start, and from the third start on the same file. The other errors are counted and printed.
     */
    private static int checkOneKey(List<String> violations, String what, KeyboardLayout layout, List<Round> rounds) {
        int otherErrors = 0;
        String prefix = ACTION + "=";
        List<String> firstOwn = new ArrayList<>();
        for (String key : rounds.get(0).keys) if (key.startsWith(prefix)) firstOwn.add(key);
        for (int i = 0; i < rounds.size(); i++) {
            Round round = rounds.get(i);
            for (String error : round.errors) {
                if (error.contains(ACTION)) violations.add(what + " " + where(layout, i) + ": error while reading hotkeys.txt: " + error);
                else otherErrors++;
            }
            List<String> own = new ArrayList<>();
            for (String key : round.keys) if (key.startsWith(prefix)) own.add(key);
            if (own.isEmpty()) violations.add(what + " " + where(layout, i) + ": no binding of " + ACTION);
            if (!own.equals(firstOwn)) violations.add(what + " " + where(layout, i) + ": key code of " + ACTION + " " + own + ", at the first start " + firstOwn);
            if (i > 1 && !Arrays.equals(rounds.get(i - 1).file, round.file)) {
                violations.add(what + " " + where(layout, i) + ": hotkeys.txt changed since the previous start");
            }
        }
        return otherErrors;
    }

    private static void oneKeyAtATime(KeyboardLayout layout, List<String> violations) throws Exception {
        TempHome.run("rigflow-keymap-c", data -> {
            List<String> qwertyKeys = qwertyKeysOf(layout);
            assertFalse(layout + " has keys in input/keyboard-layouts.txt", qwertyKeys.isEmpty());
            File file = new File(data, "hotkeys.txt");
            HotkeyProbe.usePrefs(layout);
            int otherErrors = 0;
            for (String key : qwertyKeys) {
                String text = "[General]\r\n" + ACTION + ": " + key + "\r\n";
                Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
                List<Round> rounds = new ArrayList<>();
                for (int i = 0; i < STARTS; i++) rounds.add(HotkeyProbe.start(file));
                otherErrors += checkOneKey(violations, "c key " + key, layout, rounds);
                // The key stays as written, except for the one pair the layout data cannot tell apart: on AZERTY both
                // APOSTROPHE and SLASH lead to GRAVE, and GRAVE is written back as SLASH (the key code stays the same).
                String expectedKey = layout == KeyboardLayout.azertyFrench && key.equals("APOSTROPHE") ? "SLASH" : key;
                for (int i = 0; i < rounds.size(); i++) {
                    String line = HotkeyProbe.lineOf(rounds.get(i).file, ACTION);
                    if (!(ACTION + ": " + expectedKey).equals(line)) {
                        violations.add("c key " + key + " " + where(layout, i) + ": the line in hotkeys.txt is <" + line + ">, expected <" + ACTION + ": " + expectedKey + ">");
                    }
                }
            }
            System.out.println("KEYMAP-BASELINE scene c (one key at a time) " + layout + ": " + qwertyKeys.size() + " keys x " + STARTS
                    + " starts, errors that do not name " + ACTION + " = " + otherErrors);
        });
    }

    private static void sceneC(KeyboardLayout layout) throws Exception {
        List<String> violations = new ArrayList<>();
        oneKeyAtATime(layout, violations);
        assertNoViolations(layout + ", one QWERTY key at a time, " + STARTS + " starts", violations);
    }

    @Test(timeout = 300000)
    public void c_azertyFrench_everyKeyOfTheLayoutMapKeepsItsCode() throws Exception {
        sceneC(KeyboardLayout.azertyFrench);
    }

    @Test(timeout = 300000)
    public void c_dvorakUS_everyKeyOfTheLayoutMapKeepsItsCode() throws Exception {
        sceneC(KeyboardLayout.dvorakUS);
    }

    @Test(timeout = 300000)
    public void c_qwertzGerman_everyKeyOfTheLayoutMapKeepsItsCode() throws Exception {
        sceneC(KeyboardLayout.qwertzGerman);
    }

    // ------------------------------------------------------------------ (d) held back: QWERTZ (Russian), a layout without entries

    @Test(timeout = 120000)
    public void d_qwertzRussian_userFileAndFirstStartKeepTheirKeys() throws Exception {
        List<String> violations = new ArrayList<>();
        userFileIsACopyOfTheDefaults(KeyboardLayout.qwertzRussian, violations);
        noUserFile(KeyboardLayout.qwertzRussian, false, violations);
        assertNoViolations("QWERTZ (Russian), " + STARTS + " starts", violations);
    }

    // ------------------------------------------------------------------ (e) QWERTY: the key names of the default file are the key codes

    @Test(timeout = 120000)
    public void e_qwerty_firstStartWithoutAUserFileKeepsTheKeyNamesOfTheDefaultFile() throws Exception {
        List<String> violations = new ArrayList<>();
        noUserFile(KeyboardLayout.qwerty, false, violations);
        assertNoViolations("QWERTY, no hotkeys.txt at the first start, " + STARTS + " starts", violations);
    }

    // ------------------------------------------------------------------ (f) the layout data

    /**
     * The names to look at: every name of every section (both sides), the key names of the default file (not the quoted characters),
     * A to Z and 0 to 9. Names are taken as they are written; the constants of Keys that are only other names of the same key code are
     * not added.
     */
    private static Set<String> namesToCheck(Map<String, Map<String, String>> maps, List<Entry> defaults) {
        Set<String> names = new TreeSet<>();
        for (Map<String, String> map : maps.values()) {
            names.addAll(map.keySet());
            names.addAll(map.values());
        }
        for (Entry entry : defaults) if (entry.name != null && !entry.isQuoted()) names.add(entry.name);
        for (char c = 'A'; c <= 'Z'; c++) names.add(String.valueOf(c));
        for (char c = '0'; c <= '9'; c++) names.add(String.valueOf(c));
        return names;
    }

    /**
     * At the key code level, a layout map is a function (names with the same key code go to the same key code) and one to one (different
     * key codes go to different key codes). A name without a Keys constant is a problem. A key that the layout has no name for (AZERTY has no
     * MINUS on the target side) is not.
     */
    private static List<String> checkLayoutData(String section, Map<String, Map<String, String>> maps, List<Entry> defaults) {
        List<String> problems = new ArrayList<>();
        Map<String, String> map = maps.get(section);
        assertNotNull("a section [" + section + "] in the layout data", map);
        Map<Integer, Set<Integer>> targetsOfSource = new TreeMap<>();
        Map<Integer, Set<String>> sourcesOfTarget = new TreeMap<>();
        Map<Integer, Set<String>> namesOfSource = new TreeMap<>();
        for (String name : namesToCheck(maps, defaults)) {
            String target = map.getOrDefault(name, name);
            Integer source = keyCode(name);
            Integer targetCode = keyCode(target);
            if (source == null) {
                problems.add("no key code for the name " + name);
                continue;
            }
            if (targetCode == null) {
                problems.add("no key code for the name " + target + " (the layout key of " + name + ")");
                continue;
            }
            targetsOfSource.computeIfAbsent(source, k -> new TreeSet<>()).add(targetCode);
            namesOfSource.computeIfAbsent(source, k -> new TreeSet<>()).add(name);
            sourcesOfTarget.computeIfAbsent(targetCode, k -> new TreeSet<>()).add(name);
        }
        for (Map.Entry<Integer, Set<Integer>> e : targetsOfSource.entrySet()) {
            if (e.getValue().size() > 1) problems.add("names of one key code " + e.getKey() + " " + namesOfSource.get(e.getKey()) + " lead to different key codes " + e.getValue());
        }
        for (Map.Entry<Integer, Set<String>> e : sourcesOfTarget.entrySet()) {
            Set<Integer> sources = new TreeSet<>();
            for (String name : e.getValue()) sources.add(keyCode(name));
            if (sources.size() > 1) problems.add("different key codes lead to the same key code " + e.getKey() + ": " + e.getValue());
        }
        return problems;
    }

    private static void dataIsOneToOne(String section, List<String> expectedProblems) throws Exception {
        String hotkeys = new String(defaultHotkeysBytes(), StandardCharsets.UTF_8);
        List<String> problems = checkLayoutData(section, readLayoutMaps(workTreeLayoutText()), parseHotkeyText(hotkeys));
        System.out.println("KEYMAP-DATA now " + section + ": " + (problems.isEmpty() ? "no problems" : problems.size() + " problems: " + problems));
        assertEquals("problems of the layout data of " + section, expectedProblems, problems);
    }

    private static byte[] defaultHotkeysBytes() {
        Headless.files();
        return defaultHotkeys();
    }

    @Test(timeout = 120000)
    public void f_dataOfDvorakUSIsOneToOne() throws Exception {
        dataIsOneToOne("dvorakUS", new ArrayList<>());
    }

    @Test(timeout = 120000)
    public void f_dataOfQwertzGermanIsOneToOne() throws Exception {
        dataIsOneToOne("qwertzGerman", new ArrayList<>());
    }

    @Test(timeout = 120000)
    public void f_dataOfQwertzRussianIsOneToOne() throws Exception {
        dataIsOneToOne("qwertzRussian", new ArrayList<>());
    }

    /** The one pair the data of AZERTY cannot tell apart: APOSTROPHE and SLASH lead to GRAVE. */
    @Test(timeout = 120000)
    public void f_dataOfAzertyFrenchIsOneToOneExceptApostropheAndSlash() throws Exception {
        dataIsOneToOne("azertyFrench", Arrays.asList("different key codes lead to the same key code " + Keys.GRAVE + ": [APOSTROPHE, SLASH]"));
    }

    /** The same check on the baseline layout fixture, printed only. */
    @Test(timeout = 120000)
    public void f_dataBeforeTheFixIsPrinted() throws Exception {
        String hotkeys = new String(defaultHotkeysBytes(), StandardCharsets.UTF_8);
        Map<String, Map<String, String>> maps = readLayoutMaps(new String(TestFixtures.resourceBytes(BEFORE_FIX_DATA), StandardCharsets.UTF_8));
        for (KeyboardLayout layout : new KeyboardLayout[]{KeyboardLayout.azertyFrench, KeyboardLayout.dvorakUS, KeyboardLayout.qwertzGerman, KeyboardLayout.qwertzRussian}) {
            List<String> problems = checkLayoutData(layout.name(), maps, parseHotkeyText(hotkeys));
            System.out.println("KEYMAP-DATA before " + layout + ": " + (problems.isEmpty() ? "no problems" : problems.size() + " problems: " + problems));
        }
    }
}
