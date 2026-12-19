package com.ownProject.rigflow.editor.ui.settings;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class SavePrefsTask implements Runnable {

    @Override
    public void run() {
        EditorGlobals.prefs.save();
    }
}

