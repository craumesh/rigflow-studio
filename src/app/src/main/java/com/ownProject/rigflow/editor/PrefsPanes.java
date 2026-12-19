package com.ownProject.rigflow.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.AtomicFiles;
import com.ownProject.rigflow.editor.files.UserDataBackups;
import com.ownProject.rigflow.editor.panes.SplitSave;
import java.nio.charset.StandardCharsets;

public class PrefsPanes {
    /** Set when views.json could not be read nor copied aside: it is then left as it is for the rest of the session. */
    private static boolean saveBlocked;
    public int version;
    public String rigflowVersion;
    public SplitSave panesSetup;
    public SplitSave panesAnimate;
    public Array<String> minimizedSetup = new Array<>();
    public Array<String> minimizedAnimate = new Array<>();

    public final void save() {
        if (EditorGlobals.ui != null) {
            if (EditorGlobals.editor.headlessFlag) {
                return;
            }
            if (EditorGlobals.editor.animateMode) {
                this.panesAnimate = new SplitSave(EditorGlobals.ui.editorSplitPane);
                this.panesAnimate.pruneEmpty();
            } else {
                this.panesSetup = new SplitSave(EditorGlobals.ui.editorSplitPane);
                this.panesSetup.pruneEmpty();
            }
        }
        this.version = 4;
        this.rigflowVersion = "1.0.0";
        synchronized (Prefs.lock) {
            if (saveBlocked) {
                return;
            }
            try {
                AtomicFiles.write(EditorGlobals.getUserDataFile("views.json"), Prefs.json.toJson(this).getBytes(StandardCharsets.UTF_8));
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to write views file:", e);
            }
        }
    }

    public static PrefsPanes loadPanePrefs() {
        synchronized (Prefs.lock) {
            FileHandle viewsFile = new FileHandle(EditorGlobals.getUserDataFile("views.json"));
            boolean unreadable = false;
            saveBlocked = false; // decided again by each load
            try {
                if (viewsFile.exists()) {
                    PrefsPanes prefsPanes = Prefs.json.fromJson(PrefsPanes.class, viewsFile.reader("UTF-8"));
                    if (prefsPanes != null) {
                        if (prefsPanes.panesSetup != null) {
                            Object prunedSetup = prefsPanes.panesSetup.pruneEmpty();
                            prefsPanes.panesSetup = prunedSetup instanceof SplitSave ? (SplitSave)prunedSetup : null;
                        }
                        if (prefsPanes.panesAnimate != null) {
                            Object prunedAnimate = prefsPanes.panesAnimate.pruneEmpty();
                            prefsPanes.panesAnimate = prunedAnimate instanceof SplitSave ? (SplitSave)prunedAnimate : null;
                        }
                        return prefsPanes;
                    }
                    unreadable = true;
                }
            }
            catch (Throwable e) {
                EditorGlobals.logError("Unable to load views file:", e);
                unreadable = viewsFile.exists();
            }
            if (unreadable && !UserDataBackups.keepUnreadable(viewsFile, "views-", ".json")) {
                saveBlocked = true;
            }
        }
        PrefsPanes prefsPanes = new PrefsPanes();
        if (EditorGlobals.prefs.panesSetup != null) {
            prefsPanes.panesSetup = EditorGlobals.prefs.panesSetup;
        }
        if (EditorGlobals.prefs.panesAnimate != null) {
            prefsPanes.panesAnimate = EditorGlobals.prefs.panesAnimate;
        }
        if (EditorGlobals.prefs.minimizedSetup != null) {
            prefsPanes.minimizedSetup = EditorGlobals.prefs.minimizedSetup;
        }
        if (EditorGlobals.prefs.minimizedAnimate != null) {
            prefsPanes.minimizedAnimate = EditorGlobals.prefs.minimizedAnimate;
        }
        prefsPanes.save();
        return prefsPanes;
    }
}

