package org.rigflow.editor.audio;

public class AudioUnavailableException extends RuntimeException {
    public boolean fatal;

    public AudioUnavailableException(String message) {
        super(message);
    }
}

