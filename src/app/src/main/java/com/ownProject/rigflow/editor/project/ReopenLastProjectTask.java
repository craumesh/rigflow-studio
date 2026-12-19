package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ReopenLastProjectTask implements Runnable {
    private FileHandle projectFile;

    public ReopenLastProjectTask(FileHandle projectFile) {
        this.projectFile = projectFile;
    }

    @Override
    public void run() {
        if (EditorGlobals.ui.mainMenu.openProject(this.projectFile)) {
            EditorGlobals.ui.mainMenu.finishProjectLoad(this.projectFile, false, false);
        }
    }
}

