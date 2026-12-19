package com.ownProject.rigflow.editor.files;

import java.io.OutputStream;

public final class NullOutputStream extends OutputStream {
    public static final NullOutputStream nullOutputStream = new NullOutputStream();

    @Override
    public void write(int b) {
    }

    @Override
    public void write(byte[] bytes) {
    }

    @Override
    public void write(byte[] bytes, int offset, int length) {
    }
}

