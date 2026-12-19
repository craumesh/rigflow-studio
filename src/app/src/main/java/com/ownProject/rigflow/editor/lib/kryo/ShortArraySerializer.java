package com.ownProject.rigflow.editor.lib.kryo;

public class ShortArraySerializer extends KryoSerializer<short[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, short[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        int length = array.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeShort(array[j]);
        }
    }

    @Override
    public short[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        short[] array = new short[--length];
        for (int j = 0; j < length; ++j) {
            array[j] = kryoInput.readShort();
        }
        return array;
    }
}

