package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.FilePathField;

public final class FilePathFieldChangeListener extends ChangeListener {
    private boolean isFolder;
    final FilePathField pathField;

    public FilePathFieldChangeListener(FilePathField field, boolean folder) {
        this.pathField = field;
        this.isFolder = folder;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (changeEvent.getTarget() == this.pathField.textField) {
            changeEvent.stop();
        }
        if (changeEvent.getTarget() != this.pathField.browseButton && changeEvent.getTarget() != this.pathField.favoriteCheckedButton) {
            return;
        }
        new FileBrowseDialog(this.isFolder ? EditorGlobals.localize("Output Folder#startcaps") : EditorGlobals.localize("Output File#startcaps"), null, null, null, this.isFolder ? RecentPathType.exportDir : RecentPathType.exportFile, null, this.isFolder, false, this.pathField.textField.getText(), changeEvent.getTarget() == this.pathField.browseButton) {
            @Override
            public FileHandle acceptFile(FileHandle fileHandle) {
                pathField.setPath(pathField.normalizePath(fileHandle.path()));
                return fileHandle;
            }
        };
    }
}

