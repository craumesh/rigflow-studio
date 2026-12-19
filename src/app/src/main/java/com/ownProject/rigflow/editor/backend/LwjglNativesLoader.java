package com.ownProject.rigflow.editor.backend;
import com.badlogic.gdx.utils.GdxNativesLoader;

/**
 * Loads the libGDX natives. LWJGL 3 finds and extracts its own natives (they are bundled in the jar
 * under windows/x64, the only platform that is bundled), so nothing else needs to be prepared here.
 */
public final class LwjglNativesLoader {
    private LwjglNativesLoader() {
    }

    public static void load() {
        GdxNativesLoader.load();
    }
}
