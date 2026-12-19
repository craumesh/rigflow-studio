package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3BitstreamException extends JavaLayerException {
    int errorCode;

    public Mp3BitstreamException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = 256;
    }

    public Mp3BitstreamException(int code, Throwable cause) {
        this("Bitstream errorcode " + Integer.toHexString(code), cause);
        this.errorCode = code;
    }
}

