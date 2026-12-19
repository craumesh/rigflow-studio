package org.rigflow.editor.app;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.utils.Os;
import com.badlogic.gdx.utils.SharedLibraryLoader;
import org.rigflow.editor.Editor;
import org.rigflow.editor.Prefs;
import org.rigflow.editor.PrefsPanes;
import org.rigflow.editor.PrefsRecent;

import java.awt.Toolkit;

/** Explicit startup phase ordering and preference bootstrapping for desktop and headless runs. */
public final class EditorBootstrap {
    public enum Phase {
        UNINITIALIZED,
        PREFS_LOADED,
        CORE_READY,
        UI_READY,
        RUNNING
    }

    private static volatile Phase phase = Phase.UNINITIALIZED;

    private EditorBootstrap() {
    }

    public static Phase currentPhase() {
        return phase;
    }

    public static synchronized void resetForTest() {
        phase = Phase.UNINITIALIZED;
    }

    public static synchronized void markPhase(Phase next) {
        if (next == null || next == Phase.UNINITIALIZED) {
            throw new IllegalStateException("Cannot transition directly to " + next);
        }
        Phase current = phase;
        switch (next) {
            case PREFS_LOADED:
                break;
            case CORE_READY:
                if (current != Phase.UNINITIALIZED && current != Phase.PREFS_LOADED && current != Phase.CORE_READY) {
                    throw new IllegalStateException("Invalid transition to CORE_READY from " + current);
                }
                break;
            case UI_READY:
                if (current != Phase.CORE_READY) {
                    throw new IllegalStateException("UI_READY requires CORE_READY, was " + current);
                }
                break;
            case RUNNING:
                if (current != Phase.UI_READY) {
                    throw new IllegalStateException("RUNNING requires UI_READY, was " + current);
                }
                break;
            default:
                throw new IllegalStateException("Unhandled phase: " + next);
        }
        phase = next;
    }

    public static void initPreferences(Editor editor) {
        EditorGlobals.uiScale = (SharedLibraryLoader.os == Os.Windows && !java.awt.GraphicsEnvironment.isHeadless())
                ? Toolkit.getDefaultToolkit().getScreenResolution() / 96.0f
                : 1.0f;
        Gdx.files = new Lwjgl3Files();
        Prefs prefs = Prefs.loadPrefs();
        EditorGlobals.prefs = prefs;
        EditorGlobals.advancedPrefs = prefs.advanced;
        PrefsRecent recent = PrefsRecent.loadRecentPrefs();
        PrefsPanes panes = PrefsPanes.loadPanePrefs();
        if (editor != null) {
            editor.prefsRecent = recent;
            editor.prefsPanes = panes;
        }
        markPhase(Phase.PREFS_LOADED);
    }
}
