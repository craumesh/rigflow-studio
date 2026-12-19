package com.ownProject.rigflow.editor.lib.kryo;
import com.badlogic.gdx.utils.IntArray;

public final class KryoIntArraySerializer extends KryoSerializer<IntArray> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, IntArray intArray) {
        int size = intArray.size;
        kryoOutput.writeVarInt(size, true);
        if (size == 0) {
            return;
        }
        int[] items = intArray.items;
        int count = intArray.size;
        for (int j = 0; j < count; ++j) {
            kryoOutput.writeVarInt(items[j], true);
        }
    }

    @Override
    public IntArray readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        int size = kryoInput.readVarInt(true);
        IntArray array = new IntArray(size);
        array.size = size;
        kryo.reference(array);
        int[] ints = array.items;
        for (int j = 0; j < size; ++j) {
            ints[j] = kryoInput.readVarInt(true);
        }
        return array;
    }
}

