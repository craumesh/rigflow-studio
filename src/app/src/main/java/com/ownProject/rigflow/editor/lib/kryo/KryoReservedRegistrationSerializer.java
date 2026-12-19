package com.ownProject.rigflow.editor.lib.kryo;

/** Placeholder serializer for classes that are registered only to keep their Kryo registration IDs; they are never serialized as values. */
public final class KryoReservedRegistrationSerializer extends KryoSerializer<Object> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, Object value) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object copy(Kryo kryo, Object original) {
        throw new UnsupportedOperationException();
    }
}

