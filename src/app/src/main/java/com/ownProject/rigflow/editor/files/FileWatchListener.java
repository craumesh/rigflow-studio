package com.ownProject.rigflow.editor.files;

public interface FileWatchListener {
    void onFileDeleted(String path);

    void onFileCreated(String path);

    void onFileModified(String path);
}

