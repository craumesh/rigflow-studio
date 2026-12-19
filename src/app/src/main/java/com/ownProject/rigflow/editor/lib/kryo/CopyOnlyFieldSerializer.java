package com.ownProject.rigflow.editor.lib.kryo;

public final class CopyOnlyFieldSerializer extends TaggedFieldSerializer {
    public CopyOnlyFieldSerializer(Kryo kryo, Class type) {
        super(kryo, type);
    }

    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, Object instance) {
        throw new UnsupportedOperationException(this.type.getName());
    }

    @Override
    public Object readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        throw new UnsupportedOperationException(type.getName());
    }
}

