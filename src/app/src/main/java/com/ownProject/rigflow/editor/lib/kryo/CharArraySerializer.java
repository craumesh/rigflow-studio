package com.ownProject.rigflow.editor.lib.kryo;

public class CharArraySerializer extends KryoSerializer<char[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, char[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        int length = array.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeChar(array[j]);
        }
    }

    @Override
    public char[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        char[] chars = new char[--length];
        for (int j = 0; j < length; ++j) {
            chars[j] = kryoInput.readChar();
        }
        return chars;
    }
}

