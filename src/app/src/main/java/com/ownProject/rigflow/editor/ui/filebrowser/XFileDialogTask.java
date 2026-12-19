package com.ownProject.rigflow.editor.ui.filebrowser;

import net.tomahawk.XFileDialog;

public final class XFileDialogTask implements Runnable {
    private FileChosenCallback resultHandler;
    private boolean isSaveDialog;
    private boolean directoriesOnly;
    private XFileDialog xFileDialog;

    public XFileDialogTask(XFileDialog xFileDialog, FileChosenCallback resultHandler, boolean isSaveDialog, boolean directoriesOnly) {
        this.xFileDialog = xFileDialog;
        this.resultHandler = resultHandler;
        this.isSaveDialog = isSaveDialog;
        this.directoriesOnly = directoriesOnly;
    }

    @Override
    public void run() {
        this.resultHandler.onFileChosen(this.xFileDialog.backend.showDialog(this.isSaveDialog ? 1 : 0, this.directoriesOnly));
    }
}

