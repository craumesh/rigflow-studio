package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import java.io.File;

public abstract class FileBrowseDialog extends EditorDialog {
    public final FileBrowser fileBrowser;
    boolean isAutoBrowse;

    public FileBrowseDialog(String title, String browserTitle, String filterDescription, String[] filterExtensions, RecentPathType primaryPathType, RecentPathType secondaryPathType, boolean selectFolders, boolean mustExist, String initialPath, boolean browseImmediately) {
        super(title);
        if (filterDescription != null && filterExtensions == null) {
            throw new IllegalArgumentException("fileExtensions cannot be null if fileType is not null.");
        }
        this.fileBrowser = new FileBrowser((browserTitle == null ? title : browserTitle), filterDescription, filterExtensions, primaryPathType, secondaryPathType, selectFolders, mustExist, initialPath, false, true) {
            @Override
            protected FileHandle acceptFile(FileHandle fileHandle) {
                return FileBrowseDialog.this.acceptFile(fileHandle);
            }

            @Override
            protected void onNativeFileChosen(FileHandle fileHandle) {
                if (!isAutoBrowse) {
                    hide();
                    return;
                }
                // No dialog was shown, so there is no hide action to report the file: report it here. The native
                // dialog calls back on another thread.
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        onFileChosen(fileHandle);
                    }
                });
            }

            @Override
            protected void onFileAccepted() {
                hide();
            }
        };
        this.setResizable(true);
        Table contentTable = this.getContentTable();
        contentTable.pad(4.0f, 10.0f, 7.0f, 10.0f);
        contentTable.add(this.fileBrowser).grow();
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Browse"), "browse"), "browse");
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), "cancel").key(Keys.ENTER, "enter").key(Keys.ESCAPE, "cancel");
        if (!browseImmediately) {
            browseImmediately = this.fileBrowser.fileEntries.isEmpty() && this.fileBrowser.folderEntries.isEmpty();
        }
        if (!browseImmediately && initialPath != null && this.fileBrowser.folderEntries.size == 1) {
            String text = null;
            if (selectFolders) {
                text = EditorGlobals.canonicalPath(this.fileBrowser.folderEntries.first().recentPath.file.file()).replace('\\', '/');
            } else if (this.fileBrowser.fileEntries.size == 1) {
                text = EditorGlobals.canonicalPath(this.fileBrowser.fileEntries.first().recentPath.file.file()).replace('\\', '/');
            }
            browseImmediately = text != null && text.equals(EditorGlobals.canonicalPath(new File(initialPath)).replace('\\', '/'));
        }
        if (browseImmediately) {
            this.isAutoBrowse = true;
            this.hiding = false;
            this.result("browse");
            return;
        }
        this.isAutoBrowse = false;
        this.show(EditorGlobals.stage);
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                fileBrowser.focusBrowser();
            }
        });
    }

    @Override
    public void pack() {
        super.pack();
        float maxHeight = EditorGlobals.scaleCeil(440.0f);
        if (this.getHeight() > maxHeight) {
            this.setHeight(maxHeight);
            this.validate();
            if (this.needsLayout()) {
                this.validate();
            }
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (EditorGlobals.ui.getTopDialog() == this) {
            this.fileBrowser.focusBrowser();
        }
        super.draw(batch, parentAlpha);
    }

    @Override
    public void onResult(Object result) {
        if (this.hiding) {
            return;
        }
        if (result.equals("browse")) {
            this.skipHideAction();
        }
        this.fileBrowser.handleAction(result);
    }

    protected abstract FileHandle acceptFile(FileHandle file);

    protected void onFileChosen(FileHandle file) {
    }

    @Override
    public Action getHideAction() {
        return Actions.sequence(super.getHideAction(), new Action() {
            @Override
            public boolean act(float delta) {
                if (fileBrowser.selectedFile != null) {
                    onFileChosen(fileBrowser.selectedFile);
                }
                return true;
            }
        });
    }

    @Override
    public void hide() {
        super.hide();
        if (!EditorGlobals.advancedPrefs.animations && this.fileBrowser.selectedFile != null) {
            this.onFileChosen(this.fileBrowser.selectedFile);
        }
    }
}

