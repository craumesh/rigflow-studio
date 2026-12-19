package com.ownProject.rigflow.editor.export;

public final class PreviewTimeoutException extends RuntimeException {
    public PreviewTimeoutException() {
        super("Preview took too long.");
    }
}

