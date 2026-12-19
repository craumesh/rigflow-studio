package com.ownProject.rigflow.editor.lib.kryo;

public class LongArraySerializer extends KryoSerializer<long[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, long[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        int length = array.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeVarLong(array[j], false);
        }
    }

    @Override
    public long[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        long[] array = new long[--length];
        for (int j = 0; j < length; ++j) {
            array[j] = kryoInput.readVarLong(false);
        }
        return array;
    }
}

