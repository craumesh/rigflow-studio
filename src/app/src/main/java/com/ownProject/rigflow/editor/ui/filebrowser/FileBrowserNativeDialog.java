package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.ui.dialog.NativeFileDialogOverlay;
import net.tomahawk.XFileDialog;

public final class FileBrowserNativeDialog extends NativeFileDialogOverlay {
    private FileHandle initialFile;
    public final FileBrowser browser;

    FileBrowserNativeDialog(FileBrowser fileBrowser, String title, String filterDescription, String[] filterExtensions, FileHandle startFile) {
        super(title, filterDescription, filterExtensions);
        this.browser = fileBrowser;
        this.initialFile = startFile;
    }

    @Override
    protected void showFileDialog(XFileDialog xFileDialog) {
        xFileDialog.setInitialPath(this.initialFile == null ? "" : this.initialFile.file().getAbsolutePath());
        xFileDialog.showLater(this.browser.selectFolders, !this.browser.selectFolders && !this.browser.mustExist, new FileBrowserChosenFileHandler(this));
    }
}

