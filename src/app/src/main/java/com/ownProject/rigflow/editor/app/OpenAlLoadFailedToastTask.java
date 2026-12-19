package com.ownProject.rigflow.editor.app;

public final class OpenAlLoadFailedToastTask implements Runnable {

    @Override
    public void run() {
        EditorGlobals.ui.showStickyToast(EditorGlobals.localize("Audio could not be initialized."));
    }
}

