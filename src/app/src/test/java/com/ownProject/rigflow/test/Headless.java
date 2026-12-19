package com.ownProject.rigflow.test;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;

import java.lang.reflect.Field;

/** Minimal global state for tests that touch editor or libGDX code without a window or GL context. */
public final class Headless {
    private Headless() {
    }

    /** scene2d (Cell defaults) reads Gdx.files; with it null, libGDX 1.14 recurses until the stack overflows. */
    public static synchronized void files() {
        if (Gdx.files == null) Gdx.files = new Lwjgl3Files();
    }

    /**
     * An Editor instance flagged headless, created without running its constructor (which builds the whole UI).
     * Enough for code that only checks EditorGlobals.editor.headlessFlag, such as EditorGlobals.assertMainThread().
     */
    public static synchronized void editor() {
        if (EditorGlobals.editor != null) return;
        try {
            Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe)unsafeField.get(null);
            Editor editor = (Editor)unsafe.allocateInstance(Editor.class);
            editor.headlessFlag = true;
            EditorGlobals.editor = editor;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
