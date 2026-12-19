package com.ownProject.rigflow.editor.lib.kryo;

import com.badlogic.gdx.utils.IntArray;
import com.esotericsoftware.reflectasm.ConstructorAccess;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;

public class Kryo {
    private Class defaultSerializer = TaggedFieldSerializer.class;
    private final ArrayList<DefaultSerializerEntry> defaultSerializers = new ArrayList<>(32);
    private final int lowPriorityDefaultSerializerCount;
    private final KryoClassResolver classResolver;
    private int nextRegisterId;
    public final MapReferenceResolver referenceResolver;
    private final IntArray readReferenceIds = new IntArray(0);
    private Object readObjectResult;
    private int copyDepth;
    private boolean shallowCopy;
    private IdentityHashMap<Object, Object> originalToCopy = new IdentityHashMap<>(1024);
    private Object needsCopyReference;

    public Kryo(KryoClassResolver resolver, MapReferenceResolver refResolver) {
        if (resolver == null) {
            throw new IllegalArgumentException("classResolver cannot be null.");
        }
        this.classResolver = resolver;
        resolver.setKryo(this);
        this.referenceResolver = refResolver;
        this.addDefaultSerializer(byte[].class, ByteArraySerializer.class);
        this.addDefaultSerializer(char[].class, CharArraySerializer.class);
        this.addDefaultSerializer(short[].class, ShortArraySerializer.class);
        this.addDefaultSerializer(int[].class, IntArraySerializer.class);
        this.addDefaultSerializer(long[].class, LongArraySerializer.class);
        this.addDefaultSerializer(float[].class, FloatArraySerializer.class);
        this.addDefaultSerializer(double[].class, DoubleArraySerializer.class);
        this.addDefaultSerializer(boolean[].class, BooleanArraySerializer.class);
        this.addDefaultSerializer(String[].class, StringArraySerializer.class);
        this.addDefaultSerializer(Object[].class, ObjectArraySerializer.class);
        this.addDefaultSerializer(Class.class, ClassSerializer.class);
        this.addDefaultSerializer(Enum.class, EnumSerializer.class);
        this.lowPriorityDefaultSerializerCount = this.defaultSerializers.size();
        this.register(Integer.TYPE, new IntSerializer());
        this.register(String.class, new StringSerializer());
        this.register(Float.TYPE, new FloatSerializer());
        this.register(Boolean.TYPE, new BooleanSerializer());
        this.register(Byte.TYPE, new ByteSerializer());
        this.register(Character.TYPE, new CharSerializer());
        this.register(Short.TYPE, new ShortSerializer());
        this.register(Long.TYPE, new LongSerializer());
        this.register(Double.TYPE, new DoubleSerializer());
    }

    private void addDefaultSerializer(Class type, Class serializerClass) {
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        if (serializerClass == null) {
            throw new IllegalArgumentException("serializerClass cannot be null.");
        }
        DefaultSerializerEntry entry = new DefaultSerializerEntry();
        entry.type = type;
        entry.serializerClass = serializerClass;
        this.defaultSerializers.add(this.defaultSerializers.size() - this.lowPriorityDefaultSerializerCount, entry);
    }

    private KryoSerializer getDefaultSerializer(Class type) {
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        if (type.isAnnotationPresent(DefaultSerializer.class)) {
            return this.createSerializer(((DefaultSerializer)type.getAnnotation(DefaultSerializer.class)).value(), type);
        }
        int count = this.defaultSerializers.size();
        for (int j = 0; j < count; ++j) {
            DefaultSerializerEntry entry = this.defaultSerializers.get(j);
            if (!entry.type.isAssignableFrom(type)) continue;
            if (entry.serializer != null) {
                return entry.serializer;
            }
            return this.createSerializer(entry.serializerClass, type);
        }
        return this.createSerializer(type);
    }

    protected KryoSerializer createSerializer(Class type) {
        return this.createSerializer(this.defaultSerializer, type);
    }

    private KryoSerializer createSerializer(Class serializerClass, Class type) {
        try {
            try {
                return (KryoSerializer)serializerClass.getConstructor(Kryo.class, Class.class).newInstance(this, type);
            }
            catch (NoSuchMethodException noKryoClassConstructor) {
                try {
                    return (KryoSerializer)serializerClass.getConstructor(Kryo.class).newInstance(this);
                }
                catch (NoSuchMethodException noKryoConstructor) {
                    try {
                        return (KryoSerializer)serializerClass.getConstructor(Class.class).newInstance(type);
                    }
                    catch (NoSuchMethodException noClassConstructor) {
                        return (KryoSerializer)serializerClass.newInstance();
                    }
                }
            }
        }
        catch (Throwable e) {
            throw new IllegalArgumentException("Unable to create serializer \"" + serializerClass.getName() + "\" for class: " + KryoUtil.className(type), e);
        }
    }

    public final KryoRegistration registerClass(Class type) {
        KryoRegistration registration = this.classResolver.getRegistration(type);
        if (registration != null) {
            return registration;
        }
        return this.register(type, this.getDefaultSerializer(type));
    }

    public final KryoRegistration register(Class type, KryoSerializer serializer) {
        KryoRegistration registration = this.classResolver.getRegistration(type);
        if (registration != null) {
            registration.setSerializer(serializer);
            return registration;
        }
        return this.classResolver.register(new KryoRegistration(type, serializer, this.getNextRegistrationId()));
    }

    private int getNextRegistrationId() {
        while (this.nextRegisterId != -2) {
            if (this.classResolver.getRegistrationById(this.nextRegisterId) == null) {
                return this.nextRegisterId;
            }
            ++this.nextRegisterId;
        }
        throw new KryoException("No registration IDs are available.");
    }

    public final KryoRegistration getRegistration(Class type) {
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        KryoRegistration registration = this.classResolver.getRegistration(type);
        if (registration == null) {
            if (Proxy.isProxyClass(type)) {
                registration = this.getRegistration(InvocationHandler.class);
            } else if (!type.isEnum() && Enum.class.isAssignableFrom(type)) {
                registration = this.getRegistration(type.getEnclosingClass());
            } else if (EnumSet.class.isAssignableFrom(type)) {
                registration = this.classResolver.getRegistration(EnumSet.class);
            }
            if (registration == null) {
                throw new IllegalArgumentException("Class is not registered: " + KryoUtil.className(type) + "\nNote: To register this class use: kryo.register(" + KryoUtil.className(type) + ".class);");
            }
        }
        return registration;
    }

    public final KryoSerializer getSerializer(Class type) {
        KryoRegistration registration = this.getRegistration(type);
        return registration.serializer;
    }

    public final KryoRegistration writeClass(KryoOutput kryoOutput, Class type) {
        if (kryoOutput == null) {
            throw new IllegalArgumentException("output cannot be null.");
        }
        return this.classResolver.writeClass(kryoOutput, type);
    }

    public final void writeObject(KryoOutput kryoOutput, Object instance) {
        if (kryoOutput == null) {
            throw new IllegalArgumentException("output cannot be null.");
        }
        if (instance == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        if (this.writeReferenceOrNull(kryoOutput, instance, false)) {
            return;
        }
        KryoRegistration registration = this.getRegistration(instance.getClass());
        registration.serializer.write(this, kryoOutput, instance);
    }

    public final void writeObject(KryoOutput kryoOutput, Object instance, KryoSerializer serializer) {
        if (kryoOutput == null) {
            throw new IllegalArgumentException("output cannot be null.");
        }
        if (instance == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        if (serializer == null) {
            throw new IllegalArgumentException("serializer cannot be null.");
        }
        if (this.writeReferenceOrNull(kryoOutput, instance, false)) {
            return;
        }
        serializer.write(this, kryoOutput, instance);
    }

    public final void writeObjectOrNull(KryoOutput kryoOutput, Object instance, KryoSerializer serializer) {
        if (kryoOutput == null) {
            throw new IllegalArgumentException("output cannot be null.");
        }
        if (serializer == null) {
            throw new IllegalArgumentException("serializer cannot be null.");
        }
        if (this.writeReferenceOrNull(kryoOutput, instance, true)) {
            return;
        }
        serializer.write(this, kryoOutput, instance);
    }

    public final void writeClassAndObject(KryoOutput kryoOutput, Object instance) {
        if (kryoOutput == null) {
            throw new IllegalArgumentException("output cannot be null.");
        }
        if (instance == null) {
            this.writeClass(kryoOutput, null);
            return;
        }
        KryoRegistration registration = this.writeClass(kryoOutput, instance.getClass());
        if (this.writeReferenceOrNull(kryoOutput, instance, false)) {
            return;
        }
        registration.serializer.write(this, kryoOutput, instance);
    }

    private boolean writeReferenceOrNull(KryoOutput kryoOutput, Object instance, boolean mayBeNull) {
        int referenceId = mayBeNull ? 1 : 0;
        if (instance == null) {
            kryoOutput.writeByte((byte)0);
            return true;
        }
        if (!this.referenceResolver.useReferences(instance.getClass())) {
            if (referenceId != 0) {
                kryoOutput.writeByte((byte)1);
            }
            return false;
        }
        referenceId = this.referenceResolver.getWrittenId(instance);
        if (referenceId != -1) {
            kryoOutput.writeVarInt(referenceId + 2, true);
            return true;
        }
        this.referenceResolver.addWrittenObject(instance);
        kryoOutput.writeByte((byte)1);
        return false;
    }

    public final KryoRegistration readClass(KryoInput kryoInput) {
        if (kryoInput == null) {
            throw new IllegalArgumentException("input cannot be null.");
        }
        return this.classResolver.readClass(kryoInput);
    }

    public final Object readObject(KryoInput kryoInput, Class type) {
        if (kryoInput == null) {
            throw new IllegalArgumentException("input cannot be null.");
        }
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        int stackSize = this.readReferenceOrNull(kryoInput, type, false);
        if (stackSize == -1) {
            return this.readObjectResult;
        }
        KryoRegistration registration = this.getRegistration(type);
        Object value = registration.serializer.readObject(this, kryoInput, type);
        if (stackSize == this.readReferenceIds.size) {
            this.reference(value);
        }
        return value;
    }

    public final Object readObjectWithSerializer(KryoInput kryoInput, Class type, KryoSerializer serializer) {
        if (kryoInput == null) {
            throw new IllegalArgumentException("input cannot be null.");
        }
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        if (serializer == null) {
            throw new IllegalArgumentException("serializer cannot be null.");
        }
        int stackSize = this.readReferenceOrNull(kryoInput, type, false);
        if (stackSize == -1) {
            return this.readObjectResult;
        }
        Object value = serializer.readObject(this, kryoInput, type);
        if (stackSize == this.readReferenceIds.size) {
            this.reference(value);
        }
        return value;
    }

    public final Object readObjectOrNull(KryoInput kryoInput, Class type, KryoSerializer serializer) {
        if (kryoInput == null) {
            throw new IllegalArgumentException("input cannot be null.");
        }
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        if (serializer == null) {
            throw new IllegalArgumentException("serializer cannot be null.");
        }
        int stackSize = this.readReferenceOrNull(kryoInput, type, true);
        if (stackSize == -1) {
            return this.readObjectResult;
        }
        Object value = serializer.readObject(this, kryoInput, type);
        if (stackSize == this.readReferenceIds.size) {
            this.reference(value);
        }
        return value;
    }

    public final Object readClassAndObject(KryoInput kryoInput) {
        if (kryoInput == null) {
            throw new IllegalArgumentException("input cannot be null.");
        }
        KryoRegistration registration = this.readClass(kryoInput);
        if (registration == null) {
            return null;
        }
        Class type = registration.type;
        int stackSize = this.readReferenceOrNull(kryoInput, type, false);
        if (stackSize == -1) {
            return this.readObjectResult;
        }
        Object value = registration.serializer.readObject(this, kryoInput, type);
        if (stackSize == this.readReferenceIds.size) {
            this.reference(value);
        }
        return value;
    }

    private int readReferenceOrNull(KryoInput kryoInput, Class type, boolean mayBeNull) {
        if (type.isPrimitive()) {
            type = KryoUtil.getWrapperClass(type);
        }
        boolean useReferences = this.referenceResolver.useReferences(type);
        int id;
        if (mayBeNull) {
            id = kryoInput.readVarInt(true);
            if (id == 0) {
                this.readObjectResult = null;
                return -1;
            }
            if (!useReferences) {
                this.readReferenceIds.add(-2);
                return this.readReferenceIds.size;
            }
        } else {
            if (!useReferences) {
                this.readReferenceIds.add(-2);
                return this.readReferenceIds.size;
            }
            id = kryoInput.readVarInt(true);
        }
        if (id == 1) {
            id = this.referenceResolver.nextReadId();
            this.readReferenceIds.add(id);
            return this.readReferenceIds.size;
        }
        this.readObjectResult = this.referenceResolver.getReadObject(id - 2);
        return -1;
    }

    public void reference(Object instance) {
        if (this.copyDepth > 0) {
            if (this.needsCopyReference != null) {
                if (instance == null) {
                    throw new IllegalArgumentException("object cannot be null.");
                }
                this.originalToCopy.put(this.needsCopyReference, instance);
                this.needsCopyReference = null;
            }
        } else if (instance != null) {
            int id = this.readReferenceIds.pop();
            if (id != -2) {
                this.referenceResolver.setReadObject(id, instance);
            }
        }
    }

    public final void reset() {
        this.referenceResolver.reset();
        this.readObjectResult = null;
        this.copyDepth = 0;
        int copiedCount = this.originalToCopy.size();
        if (copiedCount > 1024) {
            this.originalToCopy = new IdentityHashMap<>(1024);
        } else if (copiedCount > 0) {
            this.originalToCopy.clear();
        }
    }

    public final Object copy(Object original) {
        if (original == null) {
            return null;
        }
        if (this.shallowCopy) {
            return original;
        }
        ++this.copyDepth;
        try {
            Object existingCopy = this.originalToCopy.get(original);
            if (existingCopy != null) {
                return existingCopy;
            }
            this.needsCopyReference = original;
            Object copy = original instanceof Copyable ? ((Copyable)original).copy(this) : this.getSerializer(original.getClass()).copy(this, original);
            if (this.needsCopyReference != null) {
                this.reference(copy);
            }
            return copy;
        }
        finally {
            --this.copyDepth;
        }
    }

    public final Object copyShallow(Object original) {
        if (original == null) {
            return null;
        }
        ++this.copyDepth;
        this.shallowCopy = true;
        try {
            Object existingCopy = this.originalToCopy.get(original);
            if (existingCopy != null) {
                return existingCopy;
            }
            this.needsCopyReference = original;
            Object copy = original instanceof Copyable ? ((Copyable)original).copy(this) : this.getSerializer(original.getClass()).copy(this, original);
            if (this.needsCopyReference != null) {
                this.reference(copy);
            }
            return copy;
        }
        finally {
            this.shallowCopy = false;
            --this.copyDepth;
        }
    }

    private ObjectInstantiator newInstantiator(Class type) {
        Class<?> enclosingType = type.getEnclosingClass();
        boolean isNonStaticMember = enclosingType != null && type.isMemberClass() && !Modifier.isStatic(type.getModifiers());
        if (!isNonStaticMember) {
            try {
                ConstructorAccess constructorAccess = ConstructorAccess.get(type);
                return new ObjectInstantiator() {
                    @Override
                    public Object newInstance() {
                        try {
                            return constructorAccess.newInstance();
                        }
                        catch (Throwable e) {
                            throw new KryoException("Error constructing instance of class: " + KryoUtil.className(type), e);
                        }
                    }
                };
            }
            catch (Throwable ignored) {
                // no generated constructor access: fall back to reflection below
            }
        }
        try {
            Constructor constructor;
            try {
                constructor = type.getConstructor(null);
            }
            catch (Throwable e) {
                constructor = type.getDeclaredConstructor(null);
                constructor.setAccessible(true);
            }
            return new ReflectInstantiator(this, constructor, type);
        }
        catch (Exception e) {
            if (type.isMemberClass() && !Modifier.isStatic(type.getModifiers())) {
                throw new KryoException("Class cannot be created (non-static member class): " + KryoUtil.className(type));
            }
            throw new KryoException("Class cannot be created (missing no-arg constructor): " + KryoUtil.className(type));
        }
    }

    public final Object newInstance(Class type) {
        KryoRegistration targetRegistration = this.getRegistration(type);
        ObjectInstantiator instantiator = targetRegistration.instantiator;
        if (instantiator == null) {
            instantiator = this.newInstantiator(type);
            ObjectInstantiator objectInstantiator = instantiator;
            if (objectInstantiator == null) {
                throw new IllegalArgumentException("instantiator cannot be null.");
            }
            targetRegistration.instantiator = objectInstantiator;
        }
        return instantiator.newInstance();
    }

    public boolean isFinal(Class type) {
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null.");
        }
        if (type.isArray()) {
            return Modifier.isFinal(KryoUtil.getElementClass(type).getModifiers());
        }
        return Modifier.isFinal(type.getModifiers());
    }

    public static final class BooleanSerializer extends KryoSerializer<Boolean> {
        public BooleanSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Boolean value) {
            kryoOutput.writeBoolean(value);
        }

        @Override
        public Boolean readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            return kryoInput.readBoolean();
        }
    }

    public static final class ByteSerializer extends KryoSerializer<Byte> {
        public ByteSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Byte value) {
            kryoOutput.writeByte(value);
        }

        @Override
        public Byte readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            return kryoInput.readByte();
        }
    }

    public static final class CharSerializer extends KryoSerializer<Character> {
        public CharSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Character character) {
            kryoOutput.writeChar(character);
        }

        @Override
        public Character readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            return kryoInput.readChar();
        }
    }

    public static class ClassSerializer extends KryoSerializer<Class> {
        public ClassSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Class value) {
            kryo.writeClass(kryoOutput, value);
        }

        @Override
        public Class readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            KryoRegistration kryoRegistration = kryo.readClass(kryoInput);
            return kryoRegistration.type;
        }
    }

    public interface Copyable {
        Object copy(Kryo kryo);
    }

    public static final class DoubleSerializer extends KryoSerializer<Double> {
        public DoubleSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Double value) {
            kryoOutput.writeDouble(value);
        }

        @Override
        public Double readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            return kryoInput.readDouble();
        }
    }

    public static class EnumSerializer extends KryoSerializer<Enum> {
        private Object[] elements;

        public EnumSerializer(Class type) {
            this.setImmutable(true);
            this.elements = type.getEnumConstants();
            if (this.elements == null) {
                throw new IllegalArgumentException("The type must be an enum: " + type);
            }
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Enum constant) {
            if (constant == null) {
                kryoOutput.writeByte((byte)0);
                return;
            }
            kryoOutput.writeVarInt(constant.ordinal() + 1, true);
        }

        @Override
        public Enum readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            int ordinal = kryoInput.readVarInt(true);
            if (ordinal == 0) {
                return null;
            }
            if (--ordinal < 0 || ordinal > this.elements.length - 1) {
                throw new KryoException("Invalid ordinal for enum \"" + type.getName() + "\": " + ordinal);
            }
            Enum constant = (Enum)this.elements[ordinal];
            return constant;
        }
    }

    public static final class FloatSerializer extends KryoSerializer<Float> {
        public FloatSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Float value) {
            kryoOutput.writeFloat(value);
        }

        @Override
        public Float readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            return kryoInput.readFloat();
        }
    }

    public static final class IntSerializer extends KryoSerializer<Integer> {
        public IntSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Integer integer) {
            kryoOutput.writeVarInt(integer, false);
        }

        @Override
        public Integer readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            return kryoInput.readVarInt(false);
        }
    }

    public static final class LongSerializer extends KryoSerializer<Long> {
        public LongSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Long value) {
            kryoOutput.writeVarLong(value, false);
        }

        @Override
        public Long readObject(Kryo kryo, KryoInput kryoInput, Class type) {
            return kryoInput.readVarLong(false);
        }
    }

    public static final class ShortSerializer extends KryoSerializer<Short> {
        public ShortSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, Short value) {
            kryoOutput.writeShort(value);
        }

        @Override
        public Short readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
            return kryoInput.readShort();
        }
    }

    public static final class StringSerializer extends KryoSerializer<String> {
        public StringSerializer() {
            this.setImmutable(true);
        }

        @Override
        public void write(Kryo kryo, KryoOutput kryoOutput, String value) {
            kryoOutput.writeString(value);
        }

        @Override
        public String readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
            return kryoInput.readString();
        }
    }

    static final class DefaultSerializerEntry {
        Class type;
        KryoSerializer serializer;
        Class serializerClass;
    }
}
