package com.ownProject.rigflow.editor.lib.kryo;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectIntMap;
import com.badlogic.gdx.utils.ObjectIntMap.Entries;
import com.badlogic.gdx.utils.ObjectIntMap.Entry;
import com.esotericsoftware.reflectasm.FieldAccess;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.utils.NotNull;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;

/**
 * Sparse domain-namespaced field serializer for RigFlow @ModelField(id=...) model classes.
 */
public class TaggedFieldSerializer extends KryoSerializer<Object> {
    final Kryo kryo;
    final Class type;
    private CachedField[] activeFields;
    private HashMap<Integer, CachedField> fieldsById;
    FieldAccess fieldAccess;

    public TaggedFieldSerializer(Kryo kryo, Class cls) {
        this(kryo, cls, null);
    }

    public TaggedFieldSerializer(Kryo kryo, Class cls, ObjectIntMap extraFieldIds) {
        this.kryo = kryo;
        this.type = cls;
        if (cls.isInterface()) {
            throw new KryoException("Type cannot be an interface: " + cls);
        }
        if (!Modifier.isPublic(cls.getModifiers())) {
            throw new KryoException("Type must be public: " + cls);
        }

        int deprecatedCount = 0;
        Array<Field> fields = new Array<>(32);

        if (extraFieldIds != null) {
            Entries entries = extraFieldIds.entries();
            while (entries.hasNext()) {
                Entry entry = entries.next();
                try {
                    Field field = cls.getField((String)entry.key);
                    int mods = field.getModifiers();
                    if (Modifier.isTransient(mods)) continue;
                    validateField(cls, field, mods);
                    fields.add(field);
                    if (field.getAnnotation(Deprecated.class) != null) {
                        ++deprecatedCount;
                    }
                } catch (Throwable ex) {
                    throw new RuntimeException(ex);
                }
            }
        }

        for (Class c = cls; c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                int mods = field.getModifiers();
                if (field.getAnnotation(ModelField.class) == null || Modifier.isTransient(mods)) continue;
                validateField(cls, field, mods);
                fields.add(field);
                if (field.getAnnotation(Deprecated.class) != null) {
                    ++deprecatedCount;
                }
            }
        }

        if (fields.isEmpty()) {
            throw new KryoException("No @ModelField fields found: " + cls);
        }

        this.fieldAccess = FieldAccess.get(cls);
        this.fieldsById = new HashMap<Integer, CachedField>(fields.size * 2);
        this.activeFields = new CachedField[fields.size - deprecatedCount];

        int activeIdx = 0;
        for (int i = 0; i < fields.size; ++i) {
            Field field = fields.get(i);
            CachedField cachedField = this.buildCachedField(field, this.fieldAccess.getIndex(field));
            ModelField mf = field.getAnnotation(ModelField.class);
            int fieldId;
            if (mf != null) {
                fieldId = mf.id();
            } else {
                fieldId = extraFieldIds.get(field.getName(), -1);
                if (fieldId < 0) {
                    throw new KryoException("Missing field ID for " + cls.getName() + "#" + field.getName());
                }
            }
            if (this.fieldsById.containsKey(fieldId)) {
                throw new KryoException("Duplicate @ModelField id: " + fieldId + " on " + cls.getName() + "#" + field.getName());
            }
            cachedField.tag = fieldId;
            this.fieldsById.put(fieldId, cachedField);
            if (field.getAnnotation(Deprecated.class) == null) {
                this.activeFields[activeIdx++] = cachedField;
            }
        }

        // Deterministic canonical order by @ModelField id
        Arrays.sort(this.activeFields, new Comparator<CachedField>() {
            @Override
            public int compare(CachedField a, CachedField b) {
                return Integer.compare(a.tag, b.tag);
            }
        });
    }

    private static void validateField(Class cls, Field field, int mods) {
        if (Modifier.isStatic(mods)) {
            throw new KryoException("Field cannot be static: " + cls.getName() + "#" + field.getName());
        }
        if (Modifier.isFinal(mods)) {
            throw new KryoException("Field cannot be final: " + cls.getName() + "#" + field.getName());
        }
        if (!Modifier.isPublic(mods)) {
            throw new KryoException("Field must be public: " + cls.getName() + "#" + field.getName());
        }
        if (!Modifier.isPublic(field.getType().getModifiers())) {
            throw new KryoException("Field type " + field.getType().getName() + " must be public: " + cls.getName() + "#" + field.getName());
        }
    }

    private CachedField buildCachedField(Field field, int index) {
        Class<?> type = field.getType();
        CachedField cached;
        if (type.isPrimitive()) {
            if (type == Boolean.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object object) {
                    kryoOutput.writeBoolean(fieldAccess.getBoolean(object, this.accessIndex));
                }

                @Override
                public void read(KryoInput kryoInput, Object object) {
                    fieldAccess.setBoolean(object, this.accessIndex, kryoInput.readBoolean());
                }

                @Override
                public void copy(Object original, Object target) {
                    fieldAccess.setBoolean(target, this.accessIndex, fieldAccess.getBoolean(original, this.accessIndex));
                }
            };
            else if (type == Byte.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object object) {
                    kryoOutput.writeByte(fieldAccess.getByte(object, this.accessIndex));
                }

                @Override
                public void read(KryoInput kryoInput, Object object) {
                    fieldAccess.setByte(object, this.accessIndex, kryoInput.readByte());
                }

                @Override
                public void copy(Object original, Object target) {
                    fieldAccess.setByte(target, this.accessIndex, fieldAccess.getByte(original, this.accessIndex));
                }
            };
            else if (type == Character.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object object) {
                    kryoOutput.writeChar(fieldAccess.getChar(object, this.accessIndex));
                }

                @Override
                public void read(KryoInput kryoInput, Object object) {
                    fieldAccess.setChar(object, this.accessIndex, kryoInput.readChar());
                }

                @Override
                public void copy(Object original, Object target) {
                    fieldAccess.setChar(target, this.accessIndex, fieldAccess.getChar(original, this.accessIndex));
                }
            };
            else if (type == Short.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object object) {
                    kryoOutput.writeShort(fieldAccess.getShort(object, this.accessIndex));
                }

                @Override
                public void read(KryoInput kryoInput, Object object) {
                    fieldAccess.setShort(object, this.accessIndex, kryoInput.readShort());
                }

                @Override
                public void copy(Object source, Object target) {
                    fieldAccess.setShort(target, this.accessIndex, fieldAccess.getShort(source, this.accessIndex));
                }
            };
            else if (type == Integer.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object object) {
                    kryoOutput.writeVarInt(fieldAccess.getInt(object, this.accessIndex), false);
                }

                @Override
                public void read(KryoInput kryoInput, Object object) {
                    fieldAccess.setInt(object, this.accessIndex, kryoInput.readVarInt(false));
                }

                @Override
                public void copy(Object source, Object target) {
                    fieldAccess.setInt(target, this.accessIndex, fieldAccess.getInt(source, this.accessIndex));
                }
            };
            else if (type == Long.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object object) {
                    kryoOutput.writeVarLong(fieldAccess.getLong(object, this.accessIndex), false);
                }

                @Override
                public void read(KryoInput kryoInput, Object object) {
                    fieldAccess.setLong(object, this.accessIndex, kryoInput.readVarLong(false));
                }

                @Override
                public void copy(Object source, Object target) {
                    fieldAccess.setLong(target, this.accessIndex, fieldAccess.getLong(source, this.accessIndex));
                }
            };
            else if (type == Float.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object object) {
                    kryoOutput.writeFloat(fieldAccess.getFloat(object, this.accessIndex));
                }

                @Override
                public void read(KryoInput kryoInput, Object object) {
                    fieldAccess.setFloat(object, this.accessIndex, kryoInput.readFloat());
                }

                @Override
                public void copy(Object original, Object copy) {
                    fieldAccess.setFloat(copy, this.accessIndex, fieldAccess.getFloat(original, this.accessIndex));
                }
            };
            else if (type == Double.TYPE) cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object target) {
                    kryoOutput.writeDouble(fieldAccess.getDouble(target, this.accessIndex));
                }

                @Override
                public void read(KryoInput kryoInput, Object target) {
                    fieldAccess.setDouble(target, this.accessIndex, kryoInput.readDouble());
                }

                @Override
                public void copy(Object original, Object copy) {
                    fieldAccess.setDouble(copy, this.accessIndex, fieldAccess.getDouble(original, this.accessIndex));
                }
            };
            else cached = new ObjectFieldAccessor(this);
        } else if (type == String.class && !this.kryo.referenceResolver.useReferences(String.class)) {
            cached = new CachedField(this) {
                @Override
                public void write(KryoOutput kryoOutput, Object instance) {
                    kryoOutput.writeString(fieldAccess.getString(instance, this.accessIndex));
                }

                @Override
                public void read(KryoInput kryoInput, Object instance) {
                    fieldAccess.set(instance, this.accessIndex, kryoInput.readString());
                }

                @Override
                public void copy(Object original, Object target) {
                    fieldAccess.set(target, this.accessIndex, fieldAccess.getString(original, this.accessIndex));
                }
            };
        } else {
            cached = new ObjectFieldAccessor(this);
        }
        cached.field = field;
        cached.accessIndex = index;
        cached.canBeNull = !type.isPrimitive() && !field.isAnnotationPresent(NotNull.class);
        if (this.kryo.isFinal(type)) {
            cached.valueClass = type;
        }
        return cached;
    }

    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, Object instance) {
        CachedField[] fields = this.activeFields;
        kryoOutput.writeVarInt(fields.length, true);
        for (CachedField cachedField : fields) {
            kryoOutput.writeVarInt(cachedField.tag, true);
            cachedField.write(kryoOutput, instance);
        }
    }

    public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        Object instance = this.create(kryo, kryoInput, cls);
        kryo.reference(instance);
        int count = kryoInput.readVarInt(true);
        HashMap<Integer, CachedField> map = this.fieldsById;
        for (int i = 0; i < count; ++i) {
            int fieldId = kryoInput.readVarInt(true);
            CachedField cachedField = map.get(fieldId);
            if (cachedField == null) {
                throw new KryoException("Unknown @ModelField id " + fieldId + " on class " + this.type.getName());
            }
            cachedField.read(kryoInput, instance);
        }
        return instance;
    }

    public Object create(Kryo kryo, KryoInput kryoInput, Class cls) {
        return kryo.newInstance(cls);
    }

    public CachedField getField(String fieldName) {
        for (CachedField cachedField : this.activeFields) {
            if (cachedField.field.getName().equals(fieldName)) {
                return cachedField;
            }
        }
        throw new IllegalArgumentException("Field \"" + fieldName + "\" not found on class: " + this.type.getName());
    }

    public CachedField[] getFields() {
        return this.activeFields;
    }

    public Object createCopy(Kryo kryo, Object original) {
        return kryo.newInstance(original.getClass());
    }

    @Override
    public Object copy(Kryo kryo, Object original) {
        Object copy = this.createCopy(kryo, original);
        kryo.reference(copy);
        for (CachedField cachedField : this.activeFields) {
            cachedField.copy(original, copy);
        }
        return copy;
    }
}
