package com.ownProject.rigflow.editor.lib.kryo;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Entries;
import com.badlogic.gdx.utils.ObjectMap.Entry;

public final class KryoObjectMapSerializer extends KryoSerializer<ObjectMap> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, ObjectMap objectMap) {
        int size = objectMap.size;
        kryoOutput.writeVarInt(size, true);
        Entries entries = objectMap.entries();
        while (entries.hasNext()) {
            Entry entry = entries.next();
            kryo.writeClassAndObject(kryoOutput, entry.key);
            kryo.writeClassAndObject(kryoOutput, entry.value);
        }
    }

    @Override
    public ObjectMap readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        int size = kryoInput.readVarInt(true);
        ObjectMap map = new ObjectMap(size + 8);
        kryo.reference(map);
        for (int j = 0; j < size; ++j) {
            map.put(kryo.readClassAndObject(kryoInput), kryo.readClassAndObject(kryoInput));
        }
        return map;
    }
}

