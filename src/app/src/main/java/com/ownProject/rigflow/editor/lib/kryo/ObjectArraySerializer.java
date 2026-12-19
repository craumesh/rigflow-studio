package com.ownProject.rigflow.editor.lib.kryo;

import java.lang.reflect.Array;
import java.lang.reflect.Modifier;

public class ObjectArraySerializer extends KryoSerializer<Object[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, Object[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        Class elementClass = array.getClass().getComponentType();
        if (Modifier.isFinal(elementClass.getModifiers())) {
            KryoSerializer serializer = kryo.getSerializer(elementClass);
            int length = array.length;
            for (int j = 0; j < length; ++j) {
                kryo.writeObjectOrNull(kryoOutput, array[j], serializer);
            }
        } else {
            int length = array.length;
            for (int j = 0; j < length; ++j) {
                kryo.writeClassAndObject(kryoOutput, array[j]);
            }
        }
    }

    @Override
    public Object[] readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        Object[] array = (Object[])Array.newInstance(type.getComponentType(), length - 1);
        kryo.reference(array);
        Class<?> elementClass = array.getClass().getComponentType();
        if (Modifier.isFinal(elementClass.getModifiers())) {
            KryoSerializer elementSerializer = kryo.getSerializer(elementClass);
            int arrayLength = array.length;
            for (int j = 0; j < arrayLength; ++j) {
                array[j] = kryo.readObjectOrNull(kryoInput, elementClass, elementSerializer);
            }
        } else {
            int arrayLength = array.length;
            for (int j = 0; j < arrayLength; ++j) {
                array[j] = kryo.readClassAndObject(kryoInput);
            }
        }
        return array;
    }
}

