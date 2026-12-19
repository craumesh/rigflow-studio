package com.ownProject.rigflow.editor.lib.kryo;
import com.badlogic.gdx.utils.Array;

public final class KryoGdxArraySerializer extends KryoSerializer<Array> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, Array gdxArray) {
        int size = gdxArray.size;
        kryoOutput.writeVarInt(size, true);
        if (size == 0) {
            return;
        }
        Object[] items = gdxArray.items;
        int count = gdxArray.size;
        for (int j = 0; j < count; ++j) {
            kryo.writeClassAndObject(kryoOutput, items[j]);
        }
    }

    @Override
    public Array readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        int size = kryoInput.readVarInt(true);
        Array array = new Array(size);
        array.size = size;
        kryo.reference(array);
        Object[] items = array.items;
        for (int j = 0; j < size; ++j) {
            items[j] = kryo.readClassAndObject(kryoInput);
        }
        return array;
    }
}

