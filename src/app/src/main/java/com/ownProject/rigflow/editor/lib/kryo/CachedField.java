package com.ownProject.rigflow.editor.lib.kryo;

import java.lang.reflect.Field;

public abstract class CachedField {
    Field field;
    Class valueClass;
    KryoSerializer serializer;
    boolean canBeNull;
    int accessIndex;
    int tag;

    public CachedField(TaggedFieldSerializer ownerSerializer) {
    }

    public void setSerializer(KryoSerializer newSerializer) {
        this.serializer = newSerializer;
    }

    public Field getField() {
        return this.field;
    }

    public String toString() {
        return this.field.getName();
    }

    public abstract void write(KryoOutput output, Object object);

    public abstract void read(KryoInput input, Object object);

    public abstract void copy(Object original, Object target);
}

