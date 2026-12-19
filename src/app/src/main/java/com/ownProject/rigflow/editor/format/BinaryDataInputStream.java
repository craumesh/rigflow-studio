package com.ownProject.rigflow.editor.format;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

public class BinaryDataInputStream extends DataInputStream {
    public BinaryDataInputStream(InputStream inputStream) {
        super(inputStream);
    }

    public final int readVarInt(boolean optimizePositive) throws IOException {
        int b = this.readByteValue();
        int result = b & 0x7F;
        if ((b & 0x80) != 0) {
            b = this.readByteValue();
            result |= (b & 0x7F) << 7;
            if ((b & 0x80) != 0) {
                b = this.readByteValue();
                result |= (b & 0x7F) << 14;
                if ((b & 0x80) != 0) {
                    b = this.readByteValue();
                    result |= (b & 0x7F) << 21;
                    if ((b & 0x80) != 0) {
                        b = this.readByteValue();
                        result |= (b & 0x7F) << 28;
                    }
                }
            }
        }
        return optimizePositive ? result : result >>> 1 ^ -(result & 1);
    }

    private int readByteValue() throws IOException {
        int b = this.read();
        if (b < 0) {
            throw new EOFException("Unexpected end of stream reading varint");
        }
        return b;
    }
}
