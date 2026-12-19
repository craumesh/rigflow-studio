package com.ownProject.rigflow.editor.lib.kryo;

public class IntArraySerializer extends KryoSerializer<int[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, int[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        int length = array.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeVarInt(array[j], false);
        }
    }

    @Override
    public int[] readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        int[] ints = new int[--length];
        for (int j = 0; j < length; ++j) {
            ints[j] = kryoInput.readVarInt(false);
        }
        return ints;
    }
}

