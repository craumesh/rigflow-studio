package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3DecoderException extends JavaLayerException {

    private Mp3DecoderException(String message, Throwable cause) {
        super(message, cause);
    }

    public Mp3DecoderException(int code, Throwable cause) {
        this("Decoder errorcode " + Integer.toHexString(code), cause);
    }
}

