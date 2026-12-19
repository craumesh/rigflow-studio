package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.format.BinaryDataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

public final class LegacySkelInput extends BinaryDataInputStream {
    private char[] decodeBuffer = new char[32];
    public Array<String> strings;

    public LegacySkelInput(FileHandle fileHandle) {
        super(fileHandle.read(512));
    }

    public LegacySkelInput(InputStream inputStream) {
        super(inputStream);
    }

    public String readStringRef() throws IOException {
        int index = this.readVarInt(true);
        if (index == 0) {
            return null;
        }
        if (index < 0 || this.strings == null || index > this.strings.size) {
            throw new IOException("Invalid legacy string reference: " + index);
        }
        return this.strings.get(index - 1);
    }

    public String readString() throws IOException {
        int length = this.readVarInt(true);
        if (length < 0) {
            throw new IOException("Negative legacy string length: " + length);
        }
        switch (length) {
            case 0:
                return null;
            case 1:
                return "";
        }
        --length;
        if (length <= 4096) {
            if (this.decodeBuffer.length < length) {
                this.decodeBuffer = new char[length];
            }
            char[] chars = this.decodeBuffer;
            int charIndex = 0;
            int byteIndex = 0;
            while (byteIndex < length) {
                int b = this.read();
                if (b < 0) {
                    throw new EOFException();
                }
                switch (b >> 4) {
                    case 12:
                    case 13: {
                        int b2 = this.read();
                        if (b2 < 0) {
                            throw new EOFException();
                        }
                        chars[charIndex++] = (char)((b & 0x1F) << 6 | b2 & 0x3F);
                        byteIndex += 2;
                        continue;
                    }
                    case 14: {
                        int b2 = this.read();
                        int b3 = this.read();
                        if (b2 < 0 || b3 < 0) {
                            throw new EOFException();
                        }
                        chars[charIndex++] = (char)((b & 0xF) << 12 | (b2 & 0x3F) << 6 | b3 & 0x3F);
                        byteIndex += 3;
                        continue;
                    }
                }
                chars[charIndex++] = (char)b;
                ++byteIndex;
            }
            return new String(chars, 0, charIndex);
        }
        StringBuilder out = new StringBuilder(Math.min(length, 4096));
        int byteIndex = 0;
        while (byteIndex < length) {
            int b = this.read();
            if (b < 0) {
                throw new EOFException();
            }
            switch (b >> 4) {
                case 12:
                case 13: {
                    int b2 = this.read();
                    if (b2 < 0) {
                        throw new EOFException();
                    }
                    out.append((char)((b & 0x1F) << 6 | b2 & 0x3F));
                    byteIndex += 2;
                    continue;
                }
                case 14: {
                    int b2 = this.read();
                    int b3 = this.read();
                    if (b2 < 0 || b3 < 0) {
                        throw new EOFException();
                    }
                    out.append((char)((b & 0xF) << 12 | (b2 & 0x3F) << 6 | b3 & 0x3F));
                    byteIndex += 3;
                    continue;
                }
            }
            out.append((char)b);
            ++byteIndex;
        }
        return out.toString();
    }
}

