package com.ownProject.rigflow.editor.lib.kryo;

public abstract class KryoSerializer<T> {
    private boolean immutable;

    public abstract void write(Kryo kryo, KryoOutput kryoOutput, T value);

    public abstract T readObject(Kryo kryo, KryoInput kryoInput, Class type);

    public void setImmutable(boolean immutableType) {
        this.immutable = immutableType;
    }

    public Object copy(Kryo kryo, Object original) {
        if (this.immutable) {
            return original;
        }
        throw new KryoException("Serializer does not support copy: " + this.getClass().getName());
    }
}
