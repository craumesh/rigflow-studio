package org.rigflow.editor.project;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.app.EditorGlobals;

public final class OpenForwardedProjectTask implements Runnable {
    private FileHandle projectFile;

    public OpenForwardedProjectTask(FileHandle fileHandle) {
        this.projectFile = fileHandle;
    }

    @Override
    public void run() {
        if (EditorGlobals.ui.mainMenu.openProject(this.projectFile)) {
            EditorGlobals.ui.mainMenu.finishProjectLoad(this.projectFile, false, false);
        }
    }
}

