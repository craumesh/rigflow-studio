package com.ownProject.rigflow.editor.hotkey;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.KeyboardLayout;
import com.ownProject.rigflow.editor.Prefs;
import com.ownProject.rigflow.editor.app.EditorGlobals;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the hotkey locale and keyboard layout tests look at after a HotkeyManager was made: the errors it collected while reading
 * hotkeys.txt (they are shown in a dialog or a toast), its bindings, and the bytes of the file it wrote. Needs the
 * environment of {@link com.ownProject.rigflow.test.TempHome}.
 */
final class HotkeyProbe {
    private HotkeyProbe() {
    }

    /** One start of the editor: a new HotkeyManager over the user's hotkeys.txt. */
    static final class Round {
        final HotkeyManager manager;
        final List<String> errors = new ArrayList<>();
        /** One text per binding (action, modifiers, key code), sorted. */
        final List<String> keys = new ArrayList<>();
        /** hotkeys.txt after the start, null when there is none. */
        final byte[] file;

        Round(HotkeyManager manager, File hotkeysFile) throws Exception {
            this.manager = manager;
            for (String error : errorsOf(manager)) errors.add(error);
            for (HotkeyBinding binding : bindingsOf(manager)) keys.add(describe(binding));
            Collections.sort(keys);
            file = hotkeysFile.isFile() ? Files.readAllBytes(hotkeysFile.toPath()) : null;
        }
    }

    /** Prefs as a started editor has them with an up-to-date hotkeys version: HotkeyManager reads the user's hotkeys.txt as it is. */
    static Prefs usePrefs(KeyboardLayout layout) {
        Prefs prefs = new Prefs();
        prefs.hotkeysVersion = 14;
        prefs.advanced.keyboardType = layout;
        EditorGlobals.prefs = prefs;
        EditorGlobals.advancedPrefs = prefs.advanced;
        return prefs;
    }

    static Round start(File hotkeysFile) throws Exception {
        return new Round(new HotkeyManager(), hotkeysFile);
    }

    @SuppressWarnings("unchecked")
    static Array<String> errorsOf(HotkeyManager manager) throws Exception {
        Field field = HotkeyManager.class.getDeclaredField("errors");
        field.setAccessible(true);
        return (Array<String>)field.get(manager);
    }

    @SuppressWarnings("unchecked")
    static Array<HotkeyBinding> bindingsOf(HotkeyManager manager) throws Exception {
        Field field = HotkeyManager.class.getDeclaredField("bindings");
        field.setAccessible(true);
        return (Array<HotkeyBinding>)field.get(manager);
    }

    /** "Action=ctrl+shift+54": modifiers, then the libGDX key code (or the character of a quoted key); "-" for an unmapped action. */
    static String describe(HotkeyBinding binding) {
        StringBuilder text = new StringBuilder(binding.editorAction.name).append('=');
        if (binding.keyName == null && binding.keyCode == 0 && binding.keyChar == '\u0000') return text.append('-').toString();
        if (binding.ctrl) text.append("ctrl+");
        if (binding.shift) text.append("shift+");
        if (binding.alt) text.append("alt+");
        if (binding.keyChar != '\u0000') text.append('\'').append(binding.keyChar).append('\'');
        else text.append(binding.keyCode);
        return text.toString();
    }

    /** The first few lines in which two sorted lists differ ("- only in a", "+ only in b"), "" when they are equal. */
    static String diff(List<String> a, List<String> b) {
        List<String> lines = new ArrayList<>();
        for (String s : a) if (!b.contains(s)) lines.add("- " + s);
        for (String s : b) if (!a.contains(s)) lines.add("+ " + s);
        if (lines.size() > 6) {
            int more = lines.size() - 6;
            lines = new ArrayList<>(lines.subList(0, 6));
            lines.add("... " + more + " more");
        }
        return String.join("; ", lines);
    }

    /** The line "Action: keys" of hotkeys.txt for this action, or null. */
    static String lineOf(byte[] file, String action) {
        if (file == null) return null;
        for (String line : new String(file, java.nio.charset.StandardCharsets.UTF_8).split("\\r?\\n")) {
            if (line.startsWith(action + ":")) return line;
        }
        return null;
    }
}
