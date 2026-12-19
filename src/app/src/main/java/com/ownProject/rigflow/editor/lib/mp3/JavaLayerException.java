package com.ownProject.rigflow.editor.lib.mp3;

import java.io.PrintStream;

public class JavaLayerException extends Exception {
    private Throwable causeException;

    public JavaLayerException(String message, Throwable cause) {
        super(message);
        this.causeException = cause;
    }

    public void printStackTrace() {
        this.printStackTrace(System.err);
    }

    public void printStackTrace(PrintStream printStream) {
        if (this.causeException == null) {
            super.printStackTrace(printStream);
        } else {
            this.causeException.printStackTrace();
        }
    }
}

