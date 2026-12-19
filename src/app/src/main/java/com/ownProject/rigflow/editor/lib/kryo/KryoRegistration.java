package com.ownProject.rigflow.editor.lib.kryo;

public final class KryoRegistration {
    public final Class type;
    final int id;
    public KryoSerializer serializer;
    ObjectInstantiator instantiator;

    public KryoRegistration(Class registeredType, KryoSerializer initialSerializer, int registrationId) {
        if (registeredType == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        if (initialSerializer == null) {
            throw new IllegalArgumentException("serializer cannot be null.");
        }
        this.type = registeredType;
        this.serializer = initialSerializer;
        this.id = registrationId;
    }

    public void setSerializer(KryoSerializer newSerializer) {
        if (newSerializer == null) {
            throw new IllegalArgumentException("serializer cannot be null.");
        }
        this.serializer = newSerializer;
    }

    public String toString() {
        return "[" + this.id + ", " + KryoUtil.className(this.type) + "]";
    }
}

