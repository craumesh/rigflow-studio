package com.ownProject.rigflow.editor.lib.kryo;

import java.lang.reflect.Field;

final class ObjectFieldAccessor extends CachedField {
    private TaggedFieldSerializer fieldSerializer;

    ObjectFieldAccessor(TaggedFieldSerializer taggedFieldSerializer) {
        super(taggedFieldSerializer);
        this.fieldSerializer = taggedFieldSerializer;
    }

    @Override
    public void write(KryoOutput kryoOutput, Object target) {
        try {
            Object value = this.accessIndex != -1 ? this.fieldSerializer.fieldAccess.get(target, this.accessIndex) : this.field.get(target);
            KryoSerializer valueSerializer = this.serializer;
            if (this.valueClass == null) {
                if (value == null) {
                    this.fieldSerializer.kryo.writeClass(kryoOutput, null);
                    return;
                }
                KryoRegistration registration = this.fieldSerializer.kryo.writeClass(kryoOutput, value.getClass());
                if (valueSerializer == null) {
                    valueSerializer = registration.serializer;
                }
                this.fieldSerializer.kryo.writeObject(kryoOutput, value, valueSerializer);
            } else {
                if (valueSerializer == null) {
                    valueSerializer = this.fieldSerializer.kryo.getSerializer(this.valueClass);
                    this.serializer = valueSerializer;
                }
                if (this.canBeNull) {
                    this.fieldSerializer.kryo.writeObjectOrNull(kryoOutput, value, valueSerializer);
                } else {
                    if (value == null) {
                        throw new KryoException("Field value is null but canBeNull is false: " + this + " (" + target.getClass().getName() + ")");
                    }
                    this.fieldSerializer.kryo.writeObject(kryoOutput, value, valueSerializer);
                }
            }
        }
        catch (IllegalAccessException e) {
            throw new KryoException("Error accessing field: " + this + " (" + target.getClass().getName() + ")", e);
        }
        catch (KryoException e) {
            e.addTrace(this + " (" + target.getClass().getName() + ")");
            throw e;
        }
        catch (RuntimeException e) {
            KryoException wrapped = new KryoException(e);
            wrapped.addTrace(this + " (" + target.getClass().getName() + ")");
            throw wrapped;
        }
    }

    @Override
    public void read(KryoInput kryoInput, Object target) {
        try {
            Class concreteType = this.valueClass;
            KryoSerializer valueSerializer = this.serializer;
            Object value;
            if (concreteType == null) {
                KryoRegistration kryoRegistration = this.fieldSerializer.kryo.readClass(kryoInput);
                if (kryoRegistration == null) {
                    value = null;
                } else {
                    if (valueSerializer == null) {
                        valueSerializer = kryoRegistration.serializer;
                    }
                    value = this.fieldSerializer.kryo.readObjectWithSerializer(kryoInput, kryoRegistration.type, valueSerializer);
                }
            } else {
                if (valueSerializer == null) {
                    valueSerializer = this.fieldSerializer.kryo.getSerializer(this.valueClass);
                    this.serializer = valueSerializer;
                }
                value = this.canBeNull ? this.fieldSerializer.kryo.readObjectOrNull(kryoInput, concreteType, valueSerializer) : this.fieldSerializer.kryo.readObjectWithSerializer(kryoInput, concreteType, valueSerializer);
            }
            if (this.accessIndex != -1) {
                this.fieldSerializer.fieldAccess.set(target, this.accessIndex, value);
            } else {
                this.field.set(target, value);
            }
        }
        catch (IllegalAccessException e) {
            throw new KryoException("Error accessing field: " + this + " (" + this.fieldSerializer.type.getName() + ")", e);
        }
        catch (KryoException e) {
            e.addTrace(this + " (" + this.fieldSerializer.type.getName() + ")");
            throw e;
        }
        catch (RuntimeException e) {
            KryoException wrapped = new KryoException(e);
            wrapped.addTrace(this + " (" + this.fieldSerializer.type.getName() + ")");
            throw wrapped;
        }
    }

    @Override
    public void copy(Object original, Object copy) {
        try {
            if (this.accessIndex != -1) {
                this.fieldSerializer.fieldAccess.set(copy, this.accessIndex, this.fieldSerializer.kryo.copy(this.fieldSerializer.fieldAccess.get(original, this.accessIndex)));
            } else {
                this.field.set(copy, this.fieldSerializer.kryo.copy(this.field.get(original)));
            }
        }
        catch (IllegalAccessException e) {
            throw new KryoException("Error accessing field: " + this + " (" + this.fieldSerializer.type.getName() + ")", e);
        }
        catch (KryoException e) {
            e.addTrace(this + " (" + this.fieldSerializer.type.getName() + ")");
            throw e;
        }
        catch (RuntimeException e) {
            KryoException wrapped = new KryoException(e);
            wrapped.addTrace(this + " (" + this.fieldSerializer.type.getName() + ")");
            throw wrapped;
        }
    }

}

