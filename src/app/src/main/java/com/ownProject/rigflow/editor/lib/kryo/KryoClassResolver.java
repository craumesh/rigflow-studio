package com.ownProject.rigflow.editor.lib.kryo;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.ObjectMap;

public final class KryoClassResolver {
    private Kryo kryo;
    private IntMap<KryoRegistration> idToRegistration = new IntMap<>(256);
    private ObjectMap classToRegistration = new ObjectMap(256);
    private int memoizedClassId = -1;
    private KryoRegistration memoizedClassIdValue;
    private Class memoizedClass;
    private KryoRegistration memoizedClassValue;

    public void setKryo(Kryo owner) {
        this.kryo = owner;
    }

    public KryoRegistration register(KryoRegistration registration) {
        if (registration == null) {
            throw new IllegalArgumentException("registration cannot be null.");
        }
        this.classToRegistration.put(registration.type, registration);
        this.idToRegistration.put(registration.id, registration);
        if (registration.type.isPrimitive()) {
            this.classToRegistration.put(KryoUtil.getWrapperClass(registration.type), registration);
        }
        return registration;
    }

    public KryoRegistration getRegistration(Class type) {
        if (type == this.memoizedClass) {
            return this.memoizedClassValue;
        }
        KryoRegistration registration = (KryoRegistration)this.classToRegistration.get(type);
        if (registration != null) {
            this.memoizedClass = type;
            this.memoizedClassValue = registration;
        }
        return registration;
    }

    public KryoRegistration getRegistrationById(int classId) {
        return this.idToRegistration.get(classId);
    }

    public KryoRegistration writeClass(KryoOutput kryoOutput, Class type) {
        if (type == null) {
            kryoOutput.writeByte((byte)0);
            return null;
        }
        KryoRegistration registration = this.kryo.getRegistration(type);
        KryoRegistration written = registration;
        kryoOutput.writeVarInt(written.id + 2, true);
        return registration;
    }

    public KryoRegistration readClass(KryoInput kryoInput) {
        int classId = kryoInput.readVarInt(true);
        if (classId == 0) {
            return null;
        }
        if (classId == this.memoizedClassId) {
            return this.memoizedClassIdValue;
        }
        KryoRegistration registration = this.idToRegistration.get(classId - 2);
        if (registration == null) {
            throw new KryoException("Encountered unregistered class ID: " + (classId - 2));
        }
        this.memoizedClassId = classId;
        this.memoizedClassIdValue = registration;
        return registration;
    }
}

