package com.ownProject.rigflow.editor.ui.filebrowser;
import com.badlogic.gdx.files.FileHandle;

public interface FileDialogBackend {
    FileHandle showDialog(int dialogMode, boolean directoriesOnly);

    void setTitle(String title);

    void setFilter(String description, String[] extensions);

    void setPath(String path);

    void clearFilters();
}

