package com.ownProject.rigflow.test;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.ownProject.rigflow.editor.AdvancedPrefs;
import com.ownProject.rigflow.editor.Prefs;
import com.ownProject.rigflow.editor.PrefsPanes;
import com.ownProject.rigflow.editor.PrefsRecent;
import com.ownProject.rigflow.editor.app.EditorGlobals;

import java.io.File;
import java.lang.reflect.Proxy;

/**
 * A scene in the headless editor environment with user.home on a temporary folder (so prefs.json, hotkeys.txt and the
 * backup folder of the real user are never touched) and a Gdx.app that ignores posted runnables (error dialogs and toasts
 * of HotkeyManager are posted). Everything the scene changes in EditorGlobals is put back afterwards, and so are the static
 * leftovers of a scene that read a broken file: the "do not save" flag of Prefs, PrefsRecent and PrefsPanes (a static flag each, decided
 * again by every load). A scene starts without them and leaves none.
 */
public final class TempHome {
    private TempHome() {
    }

    public interface Scene {
        /** @param data the user data folder inside the temporary user.home (where prefs.json and hotkeys.txt live) */
        void run(File data) throws Exception;
    }

    public static void run(String prefix, Scene scene) throws Exception {
        File home = TestFixtures.tempDir(prefix);
        String previousHome = System.getProperty("user.home");
        System.setProperty("user.home", home.getAbsolutePath());
        try {
            TestFixtures.headless(() -> {
                Headless.files();
                Prefs previousPrefs = EditorGlobals.prefs;
                AdvancedPrefs previousAdvanced = EditorGlobals.advancedPrefs;
                Application previousApp = Gdx.app;
                boolean previousFirstRun = EditorGlobals.isFirstRun;
                boolean previousWasEmpty = PrefsRecent.wasEmpty;
                PrefsRecent previousRecent = EditorGlobals.editor.prefsRecent;
                PrefsPanes previousPanes = EditorGlobals.editor.prefsPanes;
                Cleanup.run(() -> {
                    Gdx.app = noOpApplication();
                    resetSaveBlocked();
                    scene.run(EditorGlobals.getUserDataFile("prefs.json").getParentFile());
                }, TempHome::resetSaveBlocked, () -> {
                    Gdx.app = previousApp;
                    EditorGlobals.prefs = previousPrefs;
                    EditorGlobals.advancedPrefs = previousAdvanced;
                    EditorGlobals.isFirstRun = previousFirstRun;
                    PrefsRecent.wasEmpty = previousWasEmpty;
                    EditorGlobals.editor.prefsRecent = previousRecent;
                    EditorGlobals.editor.prefsPanes = previousPanes;
                });
                return null;
            });
        } finally {
            System.setProperty("user.home", previousHome);
            TestFixtures.deleteRecursively(home);
        }
    }

    /**
     * Prefs, PrefsRecent and PrefsPanes stop saving for the rest of the session once a load found an unreadable file it could not
     * copy aside. A scene that ran into that must not leave it set, and a scene must not start with it set: one load of each on a
     * folder without files clears it. The files that load writes are removed again.
     */
    private static void resetSaveBlocked() throws Exception {
        File data = EditorGlobals.getUserDataFile("prefs.json").getParentFile();
        String[] names = {"prefs.json", "recent.json", "views.json"};
        for (String name : names) new File(data, name).delete(); // a load of a file that is there could set the flag again
        EditorGlobals.prefs = new Prefs();
        Prefs.loadPrefs();
        PrefsRecent.loadRecentPrefs();
        PrefsPanes.loadPanePrefs();
        for (String name : names) new File(data, name).delete();
    }

    private static Application noOpApplication() {
        return (Application)Proxy.newProxyInstance(Application.class.getClassLoader(), new Class<?>[]{Application.class}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "hashCode": return System.identityHashCode(proxy);
                case "equals": return proxy == args[0];
                case "toString": return "no-op Application";
            }
            Class<?> type = method.getReturnType();
            if (type == boolean.class) return false;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0f;
            if (type == double.class) return 0d;
            return null;
        });
    }
}
