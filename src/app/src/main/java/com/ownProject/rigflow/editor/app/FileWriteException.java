package com.ownProject.rigflow.editor.app;

public class FileWriteException extends RuntimeException {
    public String blockingFolderPath;

    public FileWriteException(Throwable throwable, String message) {
        super(throwable);
        this.blockingFolderPath = message;
    }
}

