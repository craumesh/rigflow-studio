package com.ownProject.rigflow.editor.lib.kryo;

public class BooleanArraySerializer extends KryoSerializer<boolean[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, boolean[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        int length = array.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeBoolean(array[j]);
        }
    }

    @Override
    public boolean[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        boolean[] array = new boolean[--length];
        for (int j = 0; j < length; ++j) {
            array[j] = kryoInput.readBoolean();
        }
        return array;
    }
}

