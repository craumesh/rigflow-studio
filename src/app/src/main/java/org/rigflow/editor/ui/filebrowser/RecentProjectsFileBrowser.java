package org.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.files.RecentPathType;
import org.rigflow.editor.welcome.OpenRecentProjectTask;

/** The welcome screen's recent project list: choosing a file opens it (after asking to save unsaved changes). */
public final class RecentProjectsFileBrowser extends FileBrowser {
    public RecentProjectsFileBrowser(String title, String description, String[] extensions, RecentPathType primaryType, RecentPathType secondaryType, boolean foldersOnly, boolean existingOnly, String startPath, boolean embedded, boolean promote) {
        super(title, description, extensions, primaryType, secondaryType, foldersOnly, existingOnly, startPath, embedded, promote);
    }

    @Override
    public FileHandle acceptFile(FileHandle fileHandle) {
        EditorGlobals.ui.runIfSaved(new OpenRecentProjectTask(fileHandle));
        return fileHandle;
    }
}
