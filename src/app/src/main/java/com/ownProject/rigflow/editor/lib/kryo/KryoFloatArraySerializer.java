package com.ownProject.rigflow.editor.lib.kryo;
import com.badlogic.gdx.utils.FloatArray;

public final class KryoFloatArraySerializer extends KryoSerializer<FloatArray> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, FloatArray floatArray) {
        int size = floatArray.size;
        kryoOutput.writeVarInt(size, true);
        if (size == 0) {
            return;
        }
        float[] floats = floatArray.items;
        for (int j = 0; j < size; ++j) {
            kryoOutput.writeFloat(floats[j]);
        }
    }

    @Override
    public FloatArray readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        int size = kryoInput.readVarInt(true);
        FloatArray array = new FloatArray(size);
        array.size = size;
        kryo.reference(array);
        float[] floats = array.items;
        for (int j = 0; j < size; ++j) {
            floats[j] = kryoInput.readFloat();
        }
        return array;
    }
}

