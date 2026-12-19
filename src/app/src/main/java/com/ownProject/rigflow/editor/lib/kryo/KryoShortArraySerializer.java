package com.ownProject.rigflow.editor.lib.kryo;
import com.badlogic.gdx.utils.ShortArray;

public final class KryoShortArraySerializer extends KryoSerializer<ShortArray> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, ShortArray shortArray) {
        int size = shortArray.size;
        kryoOutput.writeVarInt(size, true);
        if (size == 0) {
            return;
        }
        short[] values = shortArray.items;
        int count = shortArray.size;
        for (int j = 0; j < count; ++j) {
            kryoOutput.writeShort(values[j]);
        }
    }

    @Override
    public ShortArray readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int size = kryoInput.readVarInt(true);
        ShortArray result = new ShortArray(size);
        result.size = size;
        kryo.reference(result);
        short[] values = result.items;
        for (int j = 0; j < size; ++j) {
            values[j] = kryoInput.readShort();
        }
        return result;
    }
}

