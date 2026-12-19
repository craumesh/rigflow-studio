package com.ownProject.rigflow.editor;

import com.badlogic.gdx.Gdx;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyManager;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.test.DenyWrite;
import com.ownProject.rigflow.test.TempHome;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies user data backup and serialization: prefs.json, recent.json, views.json and hotkeys.txt are overwritten in place, and when one
 * of them cannot be read the editor replaces it with the defaults without keeping the original. A broken prefs.json also
 * makes HotkeyManager (hotkeysVersion 0 in the new defaults) delete the user's hotkeys.txt and write the defaults.
 * <p>
 * Wanted:
 * <ul>
 * <li>the four files hold the same bytes as before (the fix changes how they are written, not what);</li>
 * <li>an unreadable prefs.json / recent.json / views.json is copied to backup/ (prefs-1.json, recent-1.json, views-1.json) before the
 * defaults replace it;</li>
 * <li>a broken prefs.json together with a user hotkeys.txt: both are copied to backup/ (the hotkeys.txt as hotkeys-1.txt);</li>
 * <li>when backup/ cannot be written (an ACL entry denies adding files), the editor still starts (the constructors return),
 * and prefs.json and hotkeys.txt keep their original bytes, also after the session saves its prefs;</li>
 * <li>a healthy prefs.json (hotkeysVersion 14) with a hotkeys.txt that lacks one default binding and a backup/ that cannot be
 * written: hotkeys.txt keeps its bytes (the backup before rewriting it fails, as it does today).</li>
 * </ul>
 * The expected bytes of the first case are the baseline fixture files (src/app/src/test/resources/fixtures/userdata); they are
 * recorded with RIGFLOW_CAPTURE_GOLDENS=&lt;folder&gt; (see TestFixtures). Every scene runs with user.home on a temporary folder.
 */
public class UserDataBackupAndFormatTest {
    private static final byte[] BROKEN_JSON = "{ \"version\": 7, \"windowWidth\": 777,, this file is broken".getBytes(StandardCharsets.UTF_8);

    /** Runs the scene in the headless editor environment with user.home on a temporary folder and a Gdx.app that ignores posted runnables. */
    private static void inTempHome(TempHome.Scene scene) throws Exception {
        TempHome.run("rigflow-userdata-home", scene);
    }

    /** What Editor does with the prefs it loaded: HotkeyManager reads the keyboard layout from EditorGlobals.advancedPrefs. */
    private static void use(Prefs prefs) {
        EditorGlobals.prefs = prefs;
        EditorGlobals.advancedPrefs = prefs.advanced;
    }

    private static byte[] defaultHotkeys() throws Exception {
        return Gdx.files.internal("input/hotkeys.txt").readBytes();
    }

    /** The default hotkeys.txt without the Rulers binding: the file HotkeyManager rewrites (it adds the missing binding back). */
    private static byte[] hotkeysWithoutRulers() throws Exception {
        String text = new String(defaultHotkeys(), StandardCharsets.UTF_8);
        String line = "Rulers: ctrl + shift + R\r\n";
        assertTrue("the default hotkeys file has the Rulers line this test removes", text.contains(line));
        return text.replace(line, "").getBytes(StandardCharsets.UTF_8);
    }

    private static void write(File file, byte[] bytes) throws Exception {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), bytes);
    }

    private static String describe(File file, byte[] expected) throws Exception {
        if (!file.isFile()) return "missing";
        byte[] bytes = Files.readAllBytes(file.toPath());
        return Arrays.equals(bytes, expected) ? "same as the original" : "other (" + bytes.length + " bytes, original " + expected.length + ")";
    }

    // ------------------------------------------------------------------ the four files' bytes

    /** Prefs, recent and views get fixed contents; hotkeys.txt is what a first start writes. */
    @Test(timeout = 120000)
    public void writtenBytesAreTheSameAsBefore() throws Exception {
        inTempHome(data -> {
            Prefs prefs = new Prefs();
            prefs.windowWidth = 1000;
            prefs.windowHeight = 700;
            prefs.hotkeysVersion = 14;
            prefs.volume = 0.25f;
            // values that no machine has as its default, so that they are written whatever the system language and scale are
            prefs.advanced.lang = "TestLanguage";
            prefs.advanced.font = "TestFont";
            prefs.advanced.fontSize = 99;
            prefs.advanced.uiScale = 3.5f;
            prefs.save();
            byte[] prefsBytes = Files.readAllBytes(new File(data, "prefs.json").toPath());

            PrefsRecent recent = new PrefsRecent();
            RecentPaths paths = new RecentPaths();
            RecentPath path = new RecentPath();
            path.path = "D:/work/sample-project.rigflow";
            path.time = 1000L;
            paths.paths.add(path);
            recent.recentFiles.put("projectFile", paths);
            recent.save();
            byte[] recentBytes = Files.readAllBytes(new File(data, "recent.json").toPath());

            PrefsPanes panes = new PrefsPanes();
            panes.minimizedSetup.add("Tree");
            panes.minimizedAnimate.add("Dopesheet");
            panes.save();
            byte[] viewsBytes = Files.readAllBytes(new File(data, "views.json").toPath());

            // a first start: no hotkeys.txt, so HotkeyManager writes the defaults
            Prefs hotkeyPrefs = new Prefs();
            hotkeyPrefs.hotkeysVersion = 14;
            use(hotkeyPrefs);
            File hotkeysFile = new File(data, "hotkeys.txt");
            assertFalse("no hotkeys.txt before", hotkeysFile.exists());
            new HotkeyManager();
            assertTrue("HotkeyManager wrote hotkeys.txt", hotkeysFile.isFile());
            byte[] hotkeysBytes = Files.readAllBytes(hotkeysFile.toPath());

            if (TestFixtures.captureDir() != null) {
                TestFixtures.captureGolden("prefs.json", prefsBytes);
                TestFixtures.captureGolden("recent.json", recentBytes);
                TestFixtures.captureGolden("views.json", viewsBytes);
                TestFixtures.captureGolden("hotkeys.txt", hotkeysBytes);
                throw new TestRunner.SkipException("captured prefs.json, recent.json, views.json, hotkeys.txt, not compared"); // a recording run compares nothing, so it must not count as a pass
            }
            assertSameBytes("prefs.json", prefsBytes);
            assertSameBytes("recent.json", recentBytes);
            assertSameBytes("views.json", viewsBytes);
            assertSameBytes("hotkeys.txt", hotkeysBytes);
        });
    }

    private static void assertSameBytes(String name, byte[] actual) throws Exception {
        byte[] expected = TestFixtures.resourceBytes("/fixtures/userdata/" + name);
        if (Arrays.equals(expected, actual)) return;
        int at = 0;
        while (at < expected.length && at < actual.length && expected[at] == actual[at]) at++;
        fail(name + " differs from the baseline fixture bytes: expected " + expected.length + " bytes, was " + actual.length + ", first difference at byte " + at);
    }

    // ------------------------------------------------------------------ unreadable files are kept in backup/

    @Test(timeout = 120000)
    public void brokenPrefsJsonIsBackedUp() throws Exception {
        inTempHome(data -> {
            write(new File(data, "prefs.json"), BROKEN_JSON);
            Prefs.loadPrefs();
            assertEquals("backup/prefs-1.json after reading a broken prefs.json", "same as the original", describe(new File(data, "backup/prefs-1.json"), BROKEN_JSON));
        });
    }

    @Test(timeout = 120000)
    public void brokenRecentJsonIsBackedUp() throws Exception {
        inTempHome(data -> {
            EditorGlobals.prefs = new Prefs(); // the fallback of loadRecentPrefs reads it
            write(new File(data, "recent.json"), BROKEN_JSON);
            PrefsRecent.loadRecentPrefs();
            assertEquals("backup/recent-1.json after reading a broken recent.json", "same as the original", describe(new File(data, "backup/recent-1.json"), BROKEN_JSON));
        });
    }

    @Test(timeout = 120000)
    public void brokenViewsJsonIsBackedUp() throws Exception {
        inTempHome(data -> {
            EditorGlobals.prefs = new Prefs(); // the fallback of loadPanePrefs reads it
            write(new File(data, "views.json"), BROKEN_JSON);
            PrefsPanes.loadPanePrefs();
            assertEquals("backup/views-1.json after reading a broken views.json", "same as the original", describe(new File(data, "backup/views-1.json"), BROKEN_JSON));
        });
    }

    /** The chain: the broken prefs.json becomes defaults (hotkeysVersion 0), which makes HotkeyManager reset the user's hotkeys.txt. */
    @Test(timeout = 120000)
    public void brokenPrefsAndUserHotkeysAreBothBackedUp() throws Exception {
        inTempHome(data -> {
            byte[] hotkeys = hotkeysWithoutRulers();
            write(new File(data, "prefs.json"), BROKEN_JSON);
            write(new File(data, "hotkeys.txt"), hotkeys);
            use(Prefs.loadPrefs());
            new HotkeyManager();
            assertEquals("backups of a broken prefs.json and the user's hotkeys.txt",
                    "prefs-1.json: same as the original; hotkeys-1.txt: same as the original",
                    "prefs-1.json: " + describe(new File(data, "backup/prefs-1.json"), BROKEN_JSON)
                            + "; hotkeys-1.txt: " + describe(new File(data, "backup/hotkeys-1.txt"), hotkeys));
        });
    }

    // ------------------------------------------------------------------ backup/ cannot be written

    /** The same chain with a backup/ that refuses new files: nothing is replaced, nothing throws, the session's prefs are not saved over the file. */
    @Test(timeout = 120000)
    public void backupDeniedKeepsBrokenPrefsAndUserHotkeys() throws Exception {
        inTempHome(data -> {
            byte[] hotkeys = hotkeysWithoutRulers();
            File backup = new File(data, "backup");
            assertTrue("backup folder", backup.mkdirs());
            write(new File(data, "prefs.json"), BROKEN_JSON);
            write(new File(data, "hotkeys.txt"), hotkeys);
            String outcome = "started";
            try (DenyWrite ignored = DenyWrite.deny(backup)) {
                try {
                    use(Prefs.loadPrefs());
                    new HotkeyManager();
                    EditorGlobals.prefs.save(); // the session saves its prefs (window size, last used values, ...)
                } catch (Throwable t) {
                    outcome = "threw " + t;
                }
            }
            assertEquals("the editor with a backup folder that cannot be written", "started; prefs.json: same as the original; hotkeys.txt: same as the original",
                    outcome + "; prefs.json: " + describe(new File(data, "prefs.json"), BROKEN_JSON)
                            + "; hotkeys.txt: " + describe(new File(data, "hotkeys.txt"), hotkeys));
        });
    }

    /**
     * A healthy prefs.json of the current hotkeys version and a hotkeys.txt that lacks one default binding: HotkeyManager
     * adds the binding and rewrites the file, after a backup of it. With a backup/ that refuses new files the backup fails and the
     * file is not rewritten (today's behavior, which must stay). Without the denial the file is rewritten (the control).
     */
    @Test(timeout = 120000)
    public void backupDeniedKeepsHotkeysThatMergeWouldRewrite() throws Exception {
        byte[] hotkeys = hotkeysWithoutRulers();
        inTempHome(data -> {
            writeHealthyPrefs(data);
            write(new File(data, "hotkeys.txt"), hotkeys);
            use(Prefs.loadPrefs());
            assertEquals("hotkeysVersion of the healthy prefs.json", 14, EditorGlobals.prefs.hotkeysVersion);
            new HotkeyManager();
            assertTrue("control without a denial: the file is rewritten with the missing binding (" + describe(new File(data, "hotkeys.txt"), hotkeys) + ")",
                    describe(new File(data, "hotkeys.txt"), hotkeys).startsWith("other"));
        });
        inTempHome(data -> {
            File backup = new File(data, "backup");
            assertTrue("backup folder", backup.mkdirs());
            writeHealthyPrefs(data);
            write(new File(data, "hotkeys.txt"), hotkeys);
            use(Prefs.loadPrefs());
            assertEquals("hotkeysVersion of the healthy prefs.json", 14, EditorGlobals.prefs.hotkeysVersion);
            String outcome = "started";
            try (DenyWrite ignored = DenyWrite.deny(backup)) {
                try {
                    new HotkeyManager();
                } catch (Throwable t) {
                    outcome = "threw " + t;
                }
            }
            assertEquals("hotkeys.txt that needs a merge, backup folder that cannot be written", "started; hotkeys.txt: same as the original",
                    outcome + "; hotkeys.txt: " + describe(new File(data, "hotkeys.txt"), hotkeys));
        });
    }

    private static void writeHealthyPrefs(File data) throws Exception {
        Prefs prefs = new Prefs();
        prefs.hotkeysVersion = 14;
        prefs.advanced.lang = "English";
        prefs.advanced.font = "Bitmap";
        prefs.save();
        assertTrue("prefs.json written", new File(data, "prefs.json").isFile());
    }
}
