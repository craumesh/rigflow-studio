package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;

public final class OpenProjectDialog extends FileBrowseDialog {
    public OpenProjectDialog(boolean browseImmediately) {
        super(EditorGlobals.localize("Open Project"), EditorGlobals.localize("Choose .rigflow File"), "Rigflow Project", new String[]{"rigflow"}, RecentPathType.projectFile, null, false, true, null, browseImmediately);
        this.fileBrowser.moveToTop = false;
    }

    @Override
    protected FileHandle acceptFile(FileHandle fileHandle) {
        EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Open Project"), EditorGlobals.localize("Loading project, please wait..."), true, true, new OpenSelectedProjectTask(fileHandle));
        return fileHandle;
    }
}

