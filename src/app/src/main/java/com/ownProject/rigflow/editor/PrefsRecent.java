package com.ownProject.rigflow.editor;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.AtomicFiles;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.files.UserDataBackups;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import java.io.File;
import java.nio.charset.StandardCharsets;
import javax.swing.filechooser.FileSystemView;

public class PrefsRecent {
    public static boolean wasEmpty;
    /** Set when recent.json could not be read nor copied aside: it is then left as it is for the rest of the session. */
    private static boolean saveBlocked;
    public int version;
    public String rigflowVersion;
    public UnstableOrderedMap recentFiles = new UnstableOrderedMap();
    public UnstableOrderedMap recentDirs = new UnstableOrderedMap();

    public final void save() {
        this.version = 3;
        this.rigflowVersion = "1.0.0";
        synchronized (Prefs.lock) {
            if (saveBlocked) {
                return;
            }
            try {
                AtomicFiles.write(EditorGlobals.getUserDataFile("recent.json"), Prefs.json.toJson(this).getBytes(StandardCharsets.UTF_8));
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to write recent files:", e);
            }
        }
    }

    public static PrefsRecent loadRecentPrefs() {
        synchronized (Prefs.lock) {
            FileHandle recentFile = new FileHandle(EditorGlobals.getUserDataFile("recent.json"));
            boolean unreadable = false;
            saveBlocked = false; // decided again by each load
            try {
                if (recentFile.exists()) {
                    PrefsRecent prefsRecent = Prefs.json.fromJson(PrefsRecent.class, recentFile.reader("UTF-8"));
                    if (prefsRecent != null) {
                        return prefsRecent;
                    }
                    unreadable = true;
                }
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to load recent files:", e);
                unreadable = recentFile.exists();
            }
            if (unreadable && !UserDataBackups.keepUnreadable(recentFile, "recent-", ".json")) {
                saveBlocked = true;
            }
        }
        PrefsRecent prefsRecent = new PrefsRecent();
        if (EditorGlobals.prefs != null) {
            if (EditorGlobals.prefs.recentDirs != null && prefsRecent.recentDirs.isEmpty()) {
                prefsRecent.recentDirs.putAll(EditorGlobals.prefs.recentDirs);
            }
            if (EditorGlobals.prefs.recentFiles != null && prefsRecent.recentFiles.isEmpty()) {
                prefsRecent.recentFiles.putAll(EditorGlobals.prefs.recentFiles);
            }
        }
        if (EditorGlobals.editor != null) {
            EditorGlobals.editor.prefsRecent = prefsRecent;
        }
        if (EditorGlobals.editor == null || !EditorGlobals.editor.headlessFlag) {
            try {
                File homeDirectory = FileSystemView.getFileSystemView().getHomeDirectory();
                seedHomeFavorite(prefsRecent, homeDirectory);
            }
            catch (Throwable e) {
                EditorGlobals.logWarning("Unable to add home directory favorite:", e);
            }
        }
        prefsRecent.save();
        wasEmpty = true;
        return prefsRecent;
    }

    /** Adds {@code homeDirectory} to {@code prefsRecent.recentDirs} as a favorite without relying on main-thread assertions. */
    public static boolean seedHomeFavorite(PrefsRecent prefsRecent, File homeDirectory) {
        if (prefsRecent == null || homeDirectory == null || !homeDirectory.exists()) {
            return false;
        }
        String resolved;
        try {
            resolved = homeDirectory.getCanonicalPath().replace('\\', '/');
        }
        catch (java.io.IOException e) {
            resolved = homeDirectory.getAbsolutePath().replace('\\', '/');
        }
        if (!resolved.endsWith("/")) {
            resolved += '/';
        }
        String key = RecentPathType.dirs.name();
        RecentPaths recentPaths = (RecentPaths)prefsRecent.recentDirs.get(key);
        if (recentPaths == null) {
            recentPaths = new RecentPaths();
            prefsRecent.recentDirs.put(key, recentPaths);
        }
        for (int i = 0; i < recentPaths.paths.size; ++i) {
            RecentPath existing = recentPaths.paths.get(i);
            if (existing != null && existing.path != null
                    && (EditorGlobals.isWindows ? existing.path.equalsIgnoreCase(resolved) : existing.path.equals(resolved))) {
                existing.favorite = true;
                return false;
            }
        }
        RecentPath entry = new RecentPath();
        entry.path = resolved;
        entry.time = System.currentTimeMillis();
        entry.favorite = true;
        recentPaths.paths.insert(0, entry);
        return true;
    }
}

