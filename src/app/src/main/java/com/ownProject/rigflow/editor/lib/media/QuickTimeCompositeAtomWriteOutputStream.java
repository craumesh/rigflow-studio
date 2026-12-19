package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;
import java.io.OutputStream;
import javax.imageio.stream.ImageOutputStream;

public final class QuickTimeCompositeAtomWriteOutputStream extends OutputStream {
    private ImageOutputStream imageOut;

    public QuickTimeCompositeAtomWriteOutputStream(ImageOutputStream imageOutputStream) {
        this.imageOut = imageOutputStream;
    }

    @Override
    public void write(int value) throws IOException {
        this.imageOut.write(value);
    }

    @Override
    public void write(byte[] buffer) throws IOException {
        this.write(buffer, 0, buffer.length);
    }

    @Override
    public void write(byte[] buffer, int offset, int length) throws IOException {
        this.imageOut.write(buffer, offset, length);
    }

    @Override
    public void flush() throws IOException {
        this.imageOut.flush();
    }

    @Override
    public void close() throws IOException {
        try {
            this.flush();
        }
        finally {
            this.imageOut.close();
        }
    }
}

