package com.ownProject.rigflow.editor;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.test.TempHome;
import com.ownProject.rigflow.test.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The editor reads prefs.json, recent.json and views.json one after the other with the same shared Prefs.json
 * (LwjglEditorWindow.run). Wanted: an unreadable prefs.json does not make the healthy recent.json and views.json unreadable:
 * recent.json keeps its recent file and is not copied to backup/, views.json gives the values it holds.
 * <p>
 * The scenes call the three loads in the order of the editor start and do not clear the shared Json between them. Every scene
 * runs with user.home on a temporary folder. Each scene prints a line {@code T3 <scene> prefs=... recent=... views=...}.
 */
public class BrokenPrefsIsolationTest {
    private static final String RECENT_PATH = "D:/work/audit-t3.rigflow";
    private static final byte[] BROKEN_PREFS = "{\"version\": 7, \"mute\": true".getBytes(StandardCharsets.UTF_8);

    private static final byte[] SYNTAX_ERROR_PREFS = "{ \"version\": 7, \"windowWidth\": 777,, this file is broken".getBytes(StandardCharsets.UTF_8);

    /** Runs the scene in the headless editor environment with user.home on a temporary folder and a Gdx.app that ignores posted runnables. */
    private static void inTempHome(TempHome.Scene scene) throws Exception {
        TempHome.run("rigflow-broken-prefs-home", scene);
    }

    private static void write(File file, byte[] bytes) throws Exception {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), bytes);
    }

    /** Writes a healthy recent.json (one recent project file) and views.json (two minimized panes), returns the bytes of recent.json. */
    private static byte[] writeHealthyRecentAndViews(File data) throws Exception {
        PrefsRecent recent = new PrefsRecent();
        RecentPaths paths = new RecentPaths();
        RecentPath path = new RecentPath();
        path.path = RECENT_PATH;
        path.time = 1000L;
        paths.paths.add(path);
        recent.recentFiles.put("projectFile", paths);
        recent.save();
        File recentFile = new File(data, "recent.json");
        assertTrue("recent.json written", recentFile.isFile());

        PrefsPanes panes = new PrefsPanes();
        panes.minimizedSetup.add("Tree");
        panes.minimizedAnimate.add("Dopesheet");
        panes.save();
        assertTrue("views.json written", new File(data, "views.json").isFile());
        return Files.readAllBytes(recentFile.toPath());
    }

    private static String backups(File data) {
        String[] names = new File(data, "backup").list();
        if (names == null || names.length == 0) return "none";
        Arrays.sort(names);
        return String.join(",", names);
    }

    private static boolean hasBackupStartingWith(File data, String prefix) {
        String[] names = new File(data, "backup").list();
        if (names == null) return false;
        for (String name : names) if (name.startsWith(prefix)) return true;
        return false;
    }

    /** Loads in the order of the editor start, prints the T3 line and checks that the healthy recent.json and views.json were read. */
    private static void loadAndCheck(String scene, File data, byte[] recentBefore, boolean prefsMustBeRead) throws Exception {
        Prefs prefs = Prefs.loadPrefs();
        EditorGlobals.prefs = prefs;
        PrefsRecent recent = PrefsRecent.loadRecentPrefs();
        PrefsPanes panes = PrefsPanes.loadPanePrefs();

        boolean prefsRead = prefs.mute;
        RecentPaths read = (RecentPaths)recent.recentFiles.get("projectFile");
        boolean recentRead = read != null && read.paths.size == 1 && RECENT_PATH.equals(read.paths.first().path);
        boolean viewsRead = panes.minimizedSetup.size == 1 && "Tree".equals(panes.minimizedSetup.first())
                && panes.minimizedAnimate.size == 1 && "Dopesheet".equals(panes.minimizedAnimate.first());
        boolean recentFileSame = Arrays.equals(recentBefore, Files.readAllBytes(new File(data, "recent.json").toPath()));
        boolean recentBackedUp = hasBackupStartingWith(data, "recent-");
        boolean viewsBackedUp = hasBackupStartingWith(data, "views-");
        System.out.println("T3 " + scene
                + " prefs=" + (prefsRead ? "read" : "defaults") + " (backup " + (hasBackupStartingWith(data, "prefs-") ? "prefs-*" : "none") + ")"
                + " recent=" + (recentRead ? "read" : "defaults") + " (recent.json " + (recentFileSame ? "unchanged" : "rewritten")
                + ", backup " + (recentBackedUp ? "recent-*" : "none") + ")"
                + " views=" + (viewsRead ? "read" : "defaults") + " (backup " + (viewsBackedUp ? "views-*" : "none") + ")"
                + " backup folder: " + backups(data));

        if (prefsMustBeRead) assertTrue("scene " + scene + ": the healthy prefs.json was read", prefsRead);
        assertTrue("scene " + scene + ": recent.json still has its recent file after the loads", recentRead);
        assertFalse("scene " + scene + ": recent.json was not copied to backup/ (" + backups(data) + ")", recentBackedUp);
        assertTrue("scene " + scene + ": recent.json keeps its bytes", recentFileSame);
        assertTrue("scene " + scene + ": views.json gave the values it holds", viewsRead);
        assertFalse("scene " + scene + ": views.json was not copied to backup/ (" + backups(data) + ")", viewsBackedUp);
    }

    // ------------------------------------------------------------------ scenes

    /** (a) prefs.json is cut off before its closing brace. */
    @Test(timeout = 120000)
    public void truncatedPrefsJsonDoesNotSpillToRecentAndViews() throws Exception {
        inTempHome(data -> {
            byte[] recentBefore = writeHealthyRecentAndViews(data);
            write(new File(data, "prefs.json"), BROKEN_PREFS);
            loadAndCheck("truncated-prefs", data, recentBefore, false);
        });
    }

    /** (d) prefs.json has a syntax error in the middle of its object, so the parse fails with the reader inside the object. */
    @Test(timeout = 120000)
    public void midObjectSyntaxErrorPrefsJsonDoesNotSpillToRecentAndViews() throws Exception {
        inTempHome(data -> {
            byte[] recentBefore = writeHealthyRecentAndViews(data);
            write(new File(data, "prefs.json"), SYNTAX_ERROR_PREFS);
            loadAndCheck("syntax-error-prefs", data, recentBefore, false);
        });
    }

    /** (b) control: prefs.json is healthy. */
    @Test(timeout = 120000)
    public void healthyPrefsJsonReadsRecentAndViews() throws Exception {
        inTempHome(data -> {
            byte[] recentBefore = writeHealthyRecentAndViews(data);
            Prefs prefs = new Prefs();
            prefs.mute = true;
            prefs.advanced.lang = "English";
            prefs.advanced.font = "Bitmap";
            prefs.save();
            assertTrue("prefs.json written", new File(data, "prefs.json").isFile());
            loadAndCheck("healthy-prefs", data, recentBefore, true);
        });
    }

    /** (c) prefs.json is bytes that are not JSON at all. */
    @Test(timeout = 120000)
    public void garbagePrefsJsonDoesNotSpillToRecentAndViews() throws Exception {
        inTempHome(data -> {
            byte[] recentBefore = writeHealthyRecentAndViews(data);
            byte[] garbage = new byte[256];
            for (int i = 0; i < garbage.length; i++) garbage[i] = (byte)(i * 37 + 11);
            write(new File(data, "prefs.json"), garbage);
            loadAndCheck("garbage-prefs", data, recentBefore, false);
        });
    }
}
