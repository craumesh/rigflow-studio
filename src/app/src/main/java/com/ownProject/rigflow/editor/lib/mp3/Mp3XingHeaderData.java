package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3XingHeaderData {
    public int frames;
    public int headerSize;
    public int encoderDelay;
    public int encoderPadding;
    protected int versionId;
    protected int sampleRate;
    protected int flags;
    protected int bytes;
    protected int vbrScale;
    protected byte[] toc = new byte[100];
}

