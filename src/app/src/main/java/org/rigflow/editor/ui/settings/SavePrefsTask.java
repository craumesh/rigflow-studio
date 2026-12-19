package org.rigflow.editor.ui.settings;

import org.rigflow.editor.app.EditorGlobals;

public final class SavePrefsTask implements Runnable {

    @Override
    public void run() {
        EditorGlobals.prefs.save();
    }
}

