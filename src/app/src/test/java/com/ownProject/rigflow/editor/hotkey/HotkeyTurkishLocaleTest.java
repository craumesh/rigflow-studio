package com.ownProject.rigflow.editor.hotkey;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.KeyboardLayout;
import com.ownProject.rigflow.editor.hotkey.HotkeyProbe.Round;
import com.ownProject.rigflow.test.TempHome;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.WithLocale;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies locale-safe casing: String.toUpperCase() and toLowerCase() without a locale use the default locale,
 * and in Turkish (and Azerbaijani) "shift".toUpperCase() is "SHIFT" with a dotted capital I (U+0130), so HotkeyManager does not
 * know the modifier "shift" in hotkeys.txt: the default file is read with errors and Redo (ctrl + shift + Z) loses its shift and
 * collides with Undo (ctrl + Z).
 * <p>
 * Wanted: what the editor reads and writes for hotkeys does not depend on the default locale. With the default locale set to
 * tr-TR the default hotkeys.txt is read with no error, Redo is ctrl + shift + Z (and ctrl + Y), the bindings and the bytes of the
 * file HotkeyManager writes are those of the root locale, and a hotkeys.txt written under the root locale is read the same way.
 * The held-back scene (not used when the fix was designed) is az-AZ, which has the same dotted-I rule.
 * Every scene runs with user.home on a temporary folder and puts the default locale back. See also TurkishLocaleIdentifiersTest.
 */
public class HotkeyTurkishLocaleTest {
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final Locale AZERBAIJANI = Locale.forLanguageTag("az-AZ");

    private static Round startUnder(Locale locale, File file) throws Exception {
        return WithLocale.call(locale, () -> HotkeyProbe.start(file));
    }

    /** First start with no hotkeys.txt: the defaults are read and written. */
    private static void defaultsAreReadWithoutErrors(Locale locale) throws Exception {
        TempHome.run("rigflow-tr-locale-a", data -> {
            HotkeyProbe.usePrefs(KeyboardLayout.qwerty);
            Round round = startUnder(locale, new File(data, "hotkeys.txt"));
            assertEquals("errors while reading the default hotkeys under " + locale, "[]", round.errors.toString());
        });
    }

    private static void redoIsCtrlShiftZ(Locale locale) throws Exception {
        TempHome.run("rigflow-tr-locale-b", data -> {
            HotkeyProbe.usePrefs(KeyboardLayout.qwerty);
            File file = new File(data, "hotkeys.txt");
            Round round = startUnder(locale, file);
            Array<HotkeyBinding> redo = WithLocale.call(locale, () -> round.manager.getBindings("Redo"));
            boolean ctrlShiftZ = false, ctrlY = false, ctrlZ = false;
            for (HotkeyBinding binding : redo) {
                if (binding.keyCode == Keys.Z && binding.ctrl && binding.shift && !binding.alt) ctrlShiftZ = true;
                if (binding.keyCode == Keys.Y && binding.ctrl && !binding.shift && !binding.alt) ctrlY = true;
                if (binding.keyCode == Keys.Z && binding.ctrl && !binding.shift && !binding.alt) ctrlZ = true;
            }
            String bindings = redo.toString(", ");
            assertTrue("Redo has ctrl + shift + Z under " + locale + " (bindings of Redo: " + bindings + "; errors: " + round.errors + ")", ctrlShiftZ);
            assertTrue("Redo has ctrl + Y under " + locale + " (bindings of Redo: " + bindings + ")", ctrlY);
            assertFalse("Redo is not ctrl + Z, which is Undo, under " + locale + " (bindings of Redo: " + bindings + ")", ctrlZ);
        });
    }

    /** The root locale is the reference: bindings and the written file are the same under the locale, and a file written by the root locale reads back the same. */
    private static void sameAsTheRootLocale(Locale locale) throws Exception {
        TempHome.run("rigflow-tr-locale-c", data -> {
            HotkeyProbe.usePrefs(KeyboardLayout.qwerty);
            File file = new File(data, "hotkeys.txt");
            Round reference = startUnder(Locale.ROOT, file);
            assertEquals("errors while reading the default hotkeys under the root locale", "[]", reference.errors.toString());
            assertNotNull("hotkeys.txt written under the root locale", reference.file);
            assertTrue("hotkeys.txt of the root locale has a shift binding", new String(reference.file, java.nio.charset.StandardCharsets.UTF_8).contains("ctrl + shift + Z"));

            assertTrue("hotkeys.txt of the first start is deleted", file.delete());
            Round first = startUnder(locale, file);
            String keyDiff = HotkeyProbe.diff(reference.keys, first.keys);
            assertTrue("bindings after the first start under " + locale + " differ from those under the root locale: " + keyDiff, keyDiff.isEmpty());
            assertTrue("hotkeys.txt written under " + locale + " differs from the one written under the root locale ("
                    + (first.file == null ? 0 : first.file.length) + " and " + reference.file.length + " bytes)", Arrays.equals(reference.file, first.file));

            // the second start: the file written under the root locale is the user's file
            Files.write(file.toPath(), reference.file);
            Round second = startUnder(locale, file);
            assertEquals("errors while reading hotkeys.txt of the root locale under " + locale, "[]", second.errors.toString());
            keyDiff = HotkeyProbe.diff(reference.keys, second.keys);
            assertTrue("bindings of the second start under " + locale + " differ from those under the root locale: " + keyDiff, keyDiff.isEmpty());
            assertTrue("hotkeys.txt of the root locale changed at the second start under " + locale, Arrays.equals(reference.file, second.file));
        });
    }

    @Test(timeout = 120000)
    public void turkish_defaultHotkeysAreReadWithoutErrors() throws Exception {
        defaultsAreReadWithoutErrors(TURKISH);
    }

    @Test(timeout = 120000)
    public void turkish_redoIsCtrlShiftZ() throws Exception {
        redoIsCtrlShiftZ(TURKISH);
    }

    @Test(timeout = 120000)
    public void turkish_bindingsAndFileAreThoseOfTheRootLocale() throws Exception {
        sameAsTheRootLocale(TURKISH);
    }

    /** Held-back scene: Azerbaijani has the same dotted-I rule as Turkish; the three checks of the Turkish scenes in one. */
    @Test(timeout = 120000)
    public void azerbaijani_hotkeysDoNotDependOnTheLocale() throws Exception {
        defaultsAreReadWithoutErrors(AZERBAIJANI);
        redoIsCtrlShiftZ(AZERBAIJANI);
        sameAsTheRootLocale(AZERBAIJANI);
    }
}
