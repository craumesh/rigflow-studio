package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;

final class ImportDataBrowseListener extends ChangeListener {
    private ImageButton browseButton;
    private ImageButton favoriteButton;
    final ImportDataDialog importDataDialog;

    ImportDataBrowseListener(ImportDataDialog dialog, ImageButton browse, ImageButton favorite) {
        this.importDataDialog = dialog;
        this.browseButton = browse;
        this.favoriteButton = favorite;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (changeEvent.getTarget() != this.browseButton) {
            if (changeEvent.getTarget() != this.favoriteButton) {
                return;
            }
        }
        if (this.importDataDialog.fileRadio.isChecked()) {
            new FileBrowseDialog(EditorGlobals.localize("Import Data"), EditorGlobals.localize("JSON or binary file"), "Rigflow Skeleton", new String[]{"json", "rfb", "skel", "skel.bytes"}, RecentPathType.importDataFile, null, false, true, this.importDataDialog.filePathField.getText(), changeEvent.getTarget() == this.browseButton) {
                @Override
                protected FileHandle acceptFile(FileHandle fileHandle) {
                    importDataDialog.filePathField.setText(fileHandle.path());
                    importDataDialog.skeletonNameField.setText(fileHandle.nameWithoutExtension());
                    return fileHandle;
                }
            };
        } else {
            new FileBrowseDialog(EditorGlobals.localize("Import Data"), EditorGlobals.localize("Choose Folder"), null, null, RecentPathType.importDataFolder, null, true, true, this.importDataDialog.folderPathField.getText(), changeEvent.getTarget() == this.browseButton) {
                @Override
                protected FileHandle acceptFile(FileHandle fileHandle) {
                    importDataDialog.folderPathField.setText(fileHandle.path());
                    return fileHandle;
                }
            };
        }
    }
}

