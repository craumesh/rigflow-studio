package org.rigflow.editor.project;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.ui.filebrowser.FileBrowserChosenFileHandler;

public final class OpenSelectedFolderTask implements Runnable {
    private FileHandle folder;
    private FileBrowserChosenFileHandler chosenFileHandler;

    public OpenSelectedFolderTask(FileBrowserChosenFileHandler helper, FileHandle selectedFolder) {
        this.chosenFileHandler = helper;
        this.folder = selectedFolder;
    }

    @Override
    public void run() {
        this.chosenFileHandler.dialogDimmer.browser.showNativeDialog(this.folder);
    }
}

