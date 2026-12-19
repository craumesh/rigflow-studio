package com.ownProject.rigflow.editor.lib.kryo;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public class ByteArraySerializer extends KryoSerializer<byte[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, byte[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        kryoOutput.writeBytes(array);
    }

    @Override
    public byte[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        int byteCount = length - 1;
        byte[] bytes = new byte[byteCount];
        int remaining = byteCount;
        int offset = 0;
        byte[] target = bytes;
        if (target == null) {
            throw new IllegalArgumentException("bytes cannot be null.");
        }
        int copyCount = Math.min(kryoInput.limit - kryoInput.position, remaining);
        while (true) {
            EditorGlobals.arrayCopy(kryoInput.buffer, kryoInput.position, target, offset, copyCount);
            kryoInput.position += copyCount;
            remaining -= copyCount;
            if (remaining == 0) break;
            offset += copyCount;
            copyCount = Math.min(remaining, kryoInput.capacity);
            kryoInput.require(copyCount);
        }
        return bytes;
    }
}

