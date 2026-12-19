package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.OpenSelectedFolderTask;
import com.ownProject.rigflow.editor.utils.RecentPaths;

public final class FileBrowserChosenFileHandler implements FileChosenCallback {
    public final FileBrowserNativeDialog dialogDimmer;

    FileBrowserChosenFileHandler(FileBrowserNativeDialog dimmer) {
        this.dialogDimmer = dimmer;
    }

    @Override
    public void onFileChosen(FileHandle chosenFile) {
        if (chosenFile == null || this.dialogDimmer.browser.mustExist && !chosenFile.exists()) {
            return;
        }
        if (!this.dialogDimmer.browser.selectFolders && chosenFile.isDirectory()) {
            EditorGlobals.ui.showMessageDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("Please choose a file, not a folder."), false, new OpenSelectedFolderTask(this, chosenFile));
            return;
        }
        String absolutePath = chosenFile.file().getAbsolutePath();
        FileHandle fileHandle = this.dialogDimmer.browser.acceptFile(new FileHandle(absolutePath));
        if (fileHandle != null) {
            RecentPaths.addRecentPath(this.dialogDimmer.browser.recentPathType, this.dialogDimmer.browser.selectFolders, fileHandle.file().getAbsolutePath(), this.dialogDimmer.browser.moveToTop);
            this.dialogDimmer.browser.selectedFile = fileHandle;
            this.dialogDimmer.browser.onNativeFileChosen(this.dialogDimmer.browser.selectedFile);
        }
    }
}

