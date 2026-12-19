package com.ownProject.rigflow.editor.welcome;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;

/**
 * Opens a project chosen in the welcome screen's recent list: shows the loading message, then loads the project a few
 * frames later so the message is drawn before the (blocking) load starts.
 */
public final class OpenRecentProjectTask implements Runnable {
    private final FileHandle projectFile;

    public OpenRecentProjectTask(FileHandle projectFile) {
        this.projectFile = projectFile;
    }

    @Override
    public void run() {
        EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Open Project"), EditorGlobals.localize("Loading project, please wait..."), true, true, new LoadAfterFrames(this.projectFile, 3));
    }

    private static final class LoadAfterFrames implements Runnable {
        private final FileHandle projectFile;
        private int framesToWait;

        LoadAfterFrames(FileHandle projectFile, int framesToWait) {
            this.projectFile = projectFile;
            this.framesToWait = framesToWait;
        }

        @Override
        public void run() {
            if (this.framesToWait-- > 0) {
                Gdx.app.postRunnable(this);
                return;
            }
            if (EditorGlobals.ui.mainMenu.openProject(this.projectFile)) {
                EditorGlobals.ui.mainMenu.finishProjectLoad(this.projectFile, false, false);
            }
        }
    }
}
