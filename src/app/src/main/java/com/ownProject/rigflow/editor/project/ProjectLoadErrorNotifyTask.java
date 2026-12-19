package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ProjectLoadErrorNotifyTask implements Runnable {
    private FileHandle projectFile;

    public ProjectLoadErrorNotifyTask(FileHandle fileHandle) {
        this.projectFile = fileHandle;
    }

    @Override
    public void run() {
        if (!this.projectFile.exists()) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("The last loaded project could not be found:") + " " + this.projectFile.nameWithoutExtension());
        } else {
            EditorGlobals.ui.showToast(EditorGlobals.localize("The last loaded project could not be opened:") + " " + this.projectFile.nameWithoutExtension());
        }
    }
}

