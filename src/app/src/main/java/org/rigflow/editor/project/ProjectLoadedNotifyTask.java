package org.rigflow.editor.project;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.Editor;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.files.RecentPathType;

public final class ProjectLoadedNotifyTask implements Runnable {
    private FileHandle projectFile;
    private Editor editor;

    public ProjectLoadedNotifyTask(Editor editor, FileHandle fileHandle) {
        this.editor = editor;
        this.projectFile = fileHandle;
    }

    @Override
    public void run() {
        this.editor.projectIO.showWarnings();
        if (!this.editor.prefsRecent.recentFiles.containsKey(RecentPathType.projectFile.name())) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Example project loaded."));
        }
        EditorGlobals.ui.titleBarPanel.setProjectTitle(this.projectFile.nameWithoutExtension());
        EditorGlobals.ui.mainMenu.applyProjectSettings();
        EditorGlobals.ui.mainMenu.restoreViewState(false, false, false);
    }
}

