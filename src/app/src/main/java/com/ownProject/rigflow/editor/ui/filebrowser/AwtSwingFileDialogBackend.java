package com.ownProject.rigflow.editor.ui.filebrowser;
import com.badlogic.gdx.files.FileHandle;

public final class AwtSwingFileDialogBackend implements FileDialogBackend {
    private SwingFileChooserBackend chooserBackend = new SwingFileChooserBackend();
    private AwtFileDialogBackend awtDialogBackend = new AwtFileDialogBackend();

    @Override
    public FileHandle showDialog(int dialogMode, boolean directoriesOnly) {
        if (directoriesOnly) {
            return this.chooserBackend.showDialog(dialogMode, directoriesOnly);
        }
        return this.awtDialogBackend.showDialog(dialogMode, directoriesOnly);
    }

    @Override
    public void setTitle(String title) {
        this.chooserBackend.setTitle(title);
        this.awtDialogBackend.setTitle(title);
    }

    @Override
    public void setFilter(String description, String[] extensions) {
        this.chooserBackend.setFilter(description, extensions);
        this.awtDialogBackend.setFilter(description, extensions);
    }

    @Override
    public void setPath(String path) {
        if (path == null) {
            path = "";
        }
        this.chooserBackend.setPath(path);
        this.awtDialogBackend.setPath(path);
    }

    @Override
    public void clearFilters() {
        this.chooserBackend.getFileChooser().resetChoosableFileFilters();
        this.awtDialogBackend.clearFilters();
    }
}

