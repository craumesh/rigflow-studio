package com.ownProject.rigflow.editor.files;

import java.io.File;

public interface FileWatchCallback {
    void handleFile(File file) throws Throwable;
}

