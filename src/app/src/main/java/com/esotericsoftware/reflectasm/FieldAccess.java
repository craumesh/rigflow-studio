package com.esotericsoftware.reflectasm;

import com.ownProject.rigflow.editor.lib.asm.AsmClassWriter;
import com.ownProject.rigflow.editor.lib.asm.AsmLabel;
import com.ownProject.rigflow.editor.lib.asm.AsmMethodVisitor;
import com.ownProject.rigflow.editor.lib.asm.AsmType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;

public abstract class FieldAccess {
    private String[] fieldNames;
    private Field[] fields;

    public int getIndex(String fieldName) {
        for (int i = 0, n = this.fieldNames.length; i < n; ++i) {
            if (this.fieldNames[i].equals(fieldName)) {
                return i;
            }
        }
        throw new IllegalArgumentException("Unable to find non-private field: " + fieldName);
    }

    public int getIndex(Field field) {
        for (int i = 0, n = this.fields.length; i < n; ++i) {
            if (this.fields[i].equals(field)) {
                return i;
            }
        }
        throw new IllegalArgumentException("Unable to find non-private field: " + field);
    }

    public abstract void set(Object instance, int fieldIndex, Object value);

    public abstract void setBoolean(Object instance, int fieldIndex, boolean value);

    public abstract void setByte(Object instance, int fieldIndex, byte value);

    public abstract void setShort(Object instance, int fieldIndex, short value);

    public abstract void setInt(Object instance, int fieldIndex, int value);

    public abstract void setLong(Object instance, int fieldIndex, long value);

    public abstract void setDouble(Object instance, int fieldIndex, double value);

    public abstract void setFloat(Object instance, int fieldIndex, float value);

    public abstract void setChar(Object instance, int fieldIndex, char value);

    public abstract Object get(Object instance, int fieldIndex);

    public abstract String getString(Object instance, int fieldIndex);

    public abstract char getChar(Object instance, int fieldIndex);

    public abstract boolean getBoolean(Object instance, int fieldIndex);

    public abstract byte getByte(Object instance, int fieldIndex);

    public abstract short getShort(Object instance, int fieldIndex);

    public abstract int getInt(Object instance, int fieldIndex);

    public abstract long getLong(Object instance, int fieldIndex);

    public abstract double getDouble(Object instance, int fieldIndex);

    public abstract float getFloat(Object instance, int fieldIndex);

    public static FieldAccess get(Class<?> type) {
        ArrayList<Field> fields = new ArrayList<Field>();
        Class<?> nextClass = type;
        while (nextClass != Object.class) {
            for (Field field : nextClass.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) || Modifier.isPrivate(modifiers)) continue;
                fields.add(field);
            }
            nextClass = nextClass.getSuperclass();
        }
        String[] fieldNames = new String[fields.size()];
        Class[] fieldTypes = new Class[fields.size()];
        for (int i = 0, n = fieldNames.length; i < n; ++i) {
            fieldNames[i] = fields.get(i).getName();
            fieldTypes[i] = fields.get(i).getType();
        }
        String className = type.getName();
        String accessClassName = className + "FieldAccess";
        if (accessClassName.startsWith("java.")) {
            accessClassName = "reflectasm." + accessClassName;
        }
        Class<?> accessClass = null;
        AccessClassLoader loader = AccessClassLoader.get(type);
        try {
            accessClass = loader.loadClass(accessClassName);
        }
        catch (ClassNotFoundException ignored) {
            synchronized (loader) {
                try {
                    accessClass = loader.loadClass(accessClassName);
                }
                catch (ClassNotFoundException ignored2) {
                    String accessClassNameInternal = accessClassName.replace('.', '/');
                    String classNameInternal = className.replace('.', '/');
                    AsmClassWriter cw = new AsmClassWriter(0);
                    cw.visit(196653, 33, accessClassNameInternal, null, "com/esotericsoftware/reflectasm/FieldAccess", null);
                    FieldAccess.insertConstructor(cw);
                    FieldAccess.insertGetObject(cw, classNameInternal, fields);
                    FieldAccess.insertSetObject(cw, classNameInternal, fields);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.BOOLEAN_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.BOOLEAN_TYPE);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.BYTE_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.BYTE_TYPE);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.SHORT_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.SHORT_TYPE);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.INT_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.INT_TYPE);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.LONG_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.LONG_TYPE);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.DOUBLE_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.DOUBLE_TYPE);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.FLOAT_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.FLOAT_TYPE);
                    FieldAccess.insertGetPrimitive(cw, classNameInternal, fields, AsmType.CHAR_TYPE);
                    FieldAccess.insertSetPrimitive(cw, classNameInternal, fields, AsmType.CHAR_TYPE);
                    FieldAccess.insertGetString(cw, classNameInternal, fields);
                    cw.visitEnd();
                    accessClass = loader.defineClass(accessClassName, cw.toByteArray(), type);
                }
            }
        }
        try {
            FieldAccess access = (FieldAccess)accessClass.newInstance();
            access.fieldNames = fieldNames;
            access.fields = fields.toArray(new Field[fields.size()]);
            return access;
        }
        catch (Throwable t) {
            throw new RuntimeException("Error constructing field access class: " + accessClassName, t);
        }
    }

    private static void insertConstructor(AsmClassWriter cw) {
        AsmMethodVisitor mv = cw.visitMethod(1, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(25, 0);
        mv.visitMethodInsn(183, "com/esotericsoftware/reflectasm/FieldAccess", "<init>", "()V", false);
        mv.visitInsn(177);
        mv.visitMaxs(1, 1);
        mv.visitEnd();
    }

    private static void insertSetObject(AsmClassWriter cw, String classNameInternal, ArrayList<Field> fields) {
        int maxStack = 6;
        AsmMethodVisitor mv = cw.visitMethod(1, "set", "(Ljava/lang/Object;ILjava/lang/Object;)V", null, null);
        mv.visitCode();
        mv.visitVarInsn(21, 2);
        if (!fields.isEmpty()) {
            --maxStack;
            AsmLabel[] labels = new AsmLabel[fields.size()];
            for (int i = 0, n = labels.length; i < n; ++i) {
                labels[i] = new AsmLabel();
            }
            AsmLabel defaultLabel = new AsmLabel();
            mv.visitTableSwitchInsn(0, labels.length - 1, defaultLabel, labels);
            for (int i = 0, n = labels.length; i < n; ++i) {
                Field field = fields.get(i);
                AsmType fieldType = AsmType.getType(field.getType());
                mv.visitLabel(labels[i]);
                mv.visitFrame(3, 0, null, 0, null);
                mv.visitVarInsn(25, 1);
                mv.visitTypeInsn(192, classNameInternal);
                mv.visitVarInsn(25, 3);
                switch (fieldType.getSort()) {
                    case 1:
                        mv.visitTypeInsn(192, "java/lang/Boolean");
                        mv.visitMethodInsn(182, "java/lang/Boolean", "booleanValue", "()Z", false);
                        break;
                    case 3:
                        mv.visitTypeInsn(192, "java/lang/Byte");
                        mv.visitMethodInsn(182, "java/lang/Byte", "byteValue", "()B", false);
                        break;
                    case 2:
                        mv.visitTypeInsn(192, "java/lang/Character");
                        mv.visitMethodInsn(182, "java/lang/Character", "charValue", "()C", false);
                        break;
                    case 4:
                        mv.visitTypeInsn(192, "java/lang/Short");
                        mv.visitMethodInsn(182, "java/lang/Short", "shortValue", "()S", false);
                        break;
                    case 5:
                        mv.visitTypeInsn(192, "java/lang/Integer");
                        mv.visitMethodInsn(182, "java/lang/Integer", "intValue", "()I", false);
                        break;
                    case 6:
                        mv.visitTypeInsn(192, "java/lang/Float");
                        mv.visitMethodInsn(182, "java/lang/Float", "floatValue", "()F", false);
                        break;
                    case 7:
                        mv.visitTypeInsn(192, "java/lang/Long");
                        mv.visitMethodInsn(182, "java/lang/Long", "longValue", "()J", false);
                        break;
                    case 8:
                        mv.visitTypeInsn(192, "java/lang/Double");
                        mv.visitMethodInsn(182, "java/lang/Double", "doubleValue", "()D", false);
                        break;
                    case 9:
                        mv.visitTypeInsn(192, fieldType.getDescriptor());
                        break;
                    case 10:
                        mv.visitTypeInsn(192, fieldType.getInternalName());
                }
                mv.visitFieldInsn(181, classNameInternal, field.getName(), fieldType.getDescriptor());
                mv.visitInsn(177);
            }
            mv.visitLabel(defaultLabel);
            mv.visitFrame(3, 0, null, 0, null);
        }
        mv = FieldAccess.insertThrowExceptionForFieldNotFound(mv);
        mv.visitMaxs(maxStack, 4);
        mv.visitEnd();
    }

    private static void insertGetObject(AsmClassWriter cw, String classNameInternal, ArrayList<Field> fields) {
        int maxStack = 6;
        AsmMethodVisitor mv = cw.visitMethod(1, "get", "(Ljava/lang/Object;I)Ljava/lang/Object;", null, null);
        mv.visitCode();
        mv.visitVarInsn(21, 2);
        if (!fields.isEmpty()) {
            --maxStack;
            AsmLabel[] labels = new AsmLabel[fields.size()];
            for (int i = 0, n = labels.length; i < n; ++i) {
                labels[i] = new AsmLabel();
            }
            AsmLabel defaultLabel = new AsmLabel();
            mv.visitTableSwitchInsn(0, labels.length - 1, defaultLabel, labels);
            for (int i = 0, n = labels.length; i < n; ++i) {
                Field field = fields.get(i);
                mv.visitLabel(labels[i]);
                mv.visitFrame(3, 0, null, 0, null);
                mv.visitVarInsn(25, 1);
                mv.visitTypeInsn(192, classNameInternal);
                mv.visitFieldInsn(180, classNameInternal, field.getName(), AsmType.getDescriptor(field.getType()));
                AsmType fieldType = AsmType.getType(field.getType());
                switch (fieldType.getSort()) {
                    case 1:
                        mv.visitMethodInsn(184, "java/lang/Boolean", "valueOf", "(Z)Ljava/lang/Boolean;", false);
                        break;
                    case 3:
                        mv.visitMethodInsn(184, "java/lang/Byte", "valueOf", "(B)Ljava/lang/Byte;", false);
                        break;
                    case 2:
                        mv.visitMethodInsn(184, "java/lang/Character", "valueOf", "(C)Ljava/lang/Character;", false);
                        break;
                    case 4:
                        mv.visitMethodInsn(184, "java/lang/Short", "valueOf", "(S)Ljava/lang/Short;", false);
                        break;
                    case 5:
                        mv.visitMethodInsn(184, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false);
                        break;
                    case 6:
                        mv.visitMethodInsn(184, "java/lang/Float", "valueOf", "(F)Ljava/lang/Float;", false);
                        break;
                    case 7:
                        mv.visitMethodInsn(184, "java/lang/Long", "valueOf", "(J)Ljava/lang/Long;", false);
                        break;
                    case 8:
                        mv.visitMethodInsn(184, "java/lang/Double", "valueOf", "(D)Ljava/lang/Double;", false);
                }
                mv.visitInsn(176);
            }
            mv.visitLabel(defaultLabel);
            mv.visitFrame(3, 0, null, 0, null);
        }
        FieldAccess.insertThrowExceptionForFieldNotFound(mv);
        mv.visitMaxs(maxStack, 3);
        mv.visitEnd();
    }

    private static void insertGetString(AsmClassWriter cw, String classNameInternal, ArrayList<Field> fields) {
        int maxStack = 6;
        AsmMethodVisitor mv = cw.visitMethod(1, "getString", "(Ljava/lang/Object;I)Ljava/lang/String;", null, null);
        mv.visitCode();
        mv.visitVarInsn(21, 2);
        if (!fields.isEmpty()) {
            --maxStack;
            AsmLabel[] labels = new AsmLabel[fields.size()];
            AsmLabel labelForInvalidTypes = new AsmLabel();
            boolean hasAnyBadTypeLabel = false;
            for (int i = 0, n = labels.length; i < n; ++i) {
                if (fields.get(i).getType().equals(String.class)) {
                    labels[i] = new AsmLabel();
                    continue;
                }
                labels[i] = labelForInvalidTypes;
                hasAnyBadTypeLabel = true;
            }
            AsmLabel defaultLabel = new AsmLabel();
            mv.visitTableSwitchInsn(0, labels.length - 1, defaultLabel, labels);
            for (int i = 0, n = labels.length; i < n; ++i) {
                if (labels[i].equals(labelForInvalidTypes)) continue;
                mv.visitLabel(labels[i]);
                mv.visitFrame(3, 0, null, 0, null);
                mv.visitVarInsn(25, 1);
                mv.visitTypeInsn(192, classNameInternal);
                mv.visitFieldInsn(180, classNameInternal, fields.get(i).getName(), "Ljava/lang/String;");
                mv.visitInsn(176);
            }
            if (hasAnyBadTypeLabel) {
                mv.visitLabel(labelForInvalidTypes);
                mv.visitFrame(3, 0, null, 0, null);
                FieldAccess.insertThrowExceptionForFieldType(mv, "String");
            }
            mv.visitLabel(defaultLabel);
            mv.visitFrame(3, 0, null, 0, null);
        }
        FieldAccess.insertThrowExceptionForFieldNotFound(mv);
        mv.visitMaxs(maxStack, 3);
        mv.visitEnd();
    }

    private static void insertSetPrimitive(AsmClassWriter cw, String classNameInternal, ArrayList<Field> fields, AsmType primitiveType) {
        int maxStack = 6;
        int maxLocals = 4;
        String typeNameInternal = primitiveType.getDescriptor();
        int loadValueInstruction;
        String setterMethodName;
        switch (primitiveType.getSort()) {
            case 1:
                setterMethodName = "setBoolean";
                loadValueInstruction = 21;
                break;
            case 3:
                setterMethodName = "setByte";
                loadValueInstruction = 21;
                break;
            case 2:
                setterMethodName = "setChar";
                loadValueInstruction = 21;
                break;
            case 4:
                setterMethodName = "setShort";
                loadValueInstruction = 21;
                break;
            case 5:
                setterMethodName = "setInt";
                loadValueInstruction = 21;
                break;
            case 6:
                setterMethodName = "setFloat";
                loadValueInstruction = 23;
                break;
            case 7:
                setterMethodName = "setLong";
                loadValueInstruction = 22;
                ++maxLocals;
                break;
            case 8:
                setterMethodName = "setDouble";
                loadValueInstruction = 24;
                ++maxLocals;
                break;
            default:
                setterMethodName = "set";
                loadValueInstruction = 25;
        }
        AsmMethodVisitor mv = cw.visitMethod(1, setterMethodName, "(Ljava/lang/Object;I" + typeNameInternal + ")V", null, null);
        mv.visitCode();
        mv.visitVarInsn(21, 2);
        if (!fields.isEmpty()) {
            --maxStack;
            AsmLabel[] labels = new AsmLabel[fields.size()];
            AsmLabel labelForInvalidTypes = new AsmLabel();
            boolean hasAnyBadTypeLabel = false;
            for (int i = 0, n = labels.length; i < n; ++i) {
                if (AsmType.getType(fields.get(i).getType()).equals(primitiveType)) {
                    labels[i] = new AsmLabel();
                    continue;
                }
                labels[i] = labelForInvalidTypes;
                hasAnyBadTypeLabel = true;
            }
            AsmLabel defaultLabel = new AsmLabel();
            mv.visitTableSwitchInsn(0, labels.length - 1, defaultLabel, labels);
            for (int i = 0, n = labels.length; i < n; ++i) {
                if (labels[i].equals(labelForInvalidTypes)) continue;
                mv.visitLabel(labels[i]);
                mv.visitFrame(3, 0, null, 0, null);
                mv.visitVarInsn(25, 1);
                mv.visitTypeInsn(192, classNameInternal);
                mv.visitVarInsn(loadValueInstruction, 3);
                mv.visitFieldInsn(181, classNameInternal, fields.get(i).getName(), typeNameInternal);
                mv.visitInsn(177);
            }
            if (hasAnyBadTypeLabel) {
                mv.visitLabel(labelForInvalidTypes);
                mv.visitFrame(3, 0, null, 0, null);
                FieldAccess.insertThrowExceptionForFieldType(mv, primitiveType.getClassName());
            }
            mv.visitLabel(defaultLabel);
            mv.visitFrame(3, 0, null, 0, null);
        }
        mv = FieldAccess.insertThrowExceptionForFieldNotFound(mv);
        mv.visitMaxs(maxStack, maxLocals);
        mv.visitEnd();
    }

    private static void insertGetPrimitive(AsmClassWriter cw, String classNameInternal, ArrayList<Field> fields, AsmType primitiveType) {
        int maxStack = 6;
        String typeNameInternal = primitiveType.getDescriptor();
        int returnValueInstruction;
        String getterMethodName;
        switch (primitiveType.getSort()) {
            case 1:
                getterMethodName = "getBoolean";
                returnValueInstruction = 172;
                break;
            case 3:
                getterMethodName = "getByte";
                returnValueInstruction = 172;
                break;
            case 2:
                getterMethodName = "getChar";
                returnValueInstruction = 172;
                break;
            case 4:
                getterMethodName = "getShort";
                returnValueInstruction = 172;
                break;
            case 5:
                getterMethodName = "getInt";
                returnValueInstruction = 172;
                break;
            case 6:
                getterMethodName = "getFloat";
                returnValueInstruction = 174;
                break;
            case 7:
                getterMethodName = "getLong";
                returnValueInstruction = 173;
                break;
            case 8:
                getterMethodName = "getDouble";
                returnValueInstruction = 175;
                break;
            default:
                getterMethodName = "get";
                returnValueInstruction = 176;
        }
        AsmMethodVisitor mv = cw.visitMethod(1, getterMethodName, "(Ljava/lang/Object;I)" + typeNameInternal, null, null);
        mv.visitCode();
        mv.visitVarInsn(21, 2);
        if (!fields.isEmpty()) {
            --maxStack;
            AsmLabel[] labels = new AsmLabel[fields.size()];
            AsmLabel labelForInvalidTypes = new AsmLabel();
            boolean hasAnyBadTypeLabel = false;
            for (int i = 0, n = labels.length; i < n; ++i) {
                if (AsmType.getType(fields.get(i).getType()).equals(primitiveType)) {
                    labels[i] = new AsmLabel();
                    continue;
                }
                labels[i] = labelForInvalidTypes;
                hasAnyBadTypeLabel = true;
            }
            AsmLabel defaultLabel = new AsmLabel();
            mv.visitTableSwitchInsn(0, labels.length - 1, defaultLabel, labels);
            for (int i = 0, n = labels.length; i < n; ++i) {
                Field field = fields.get(i);
                if (labels[i].equals(labelForInvalidTypes)) continue;
                mv.visitLabel(labels[i]);
                mv.visitFrame(3, 0, null, 0, null);
                mv.visitVarInsn(25, 1);
                mv.visitTypeInsn(192, classNameInternal);
                mv.visitFieldInsn(180, classNameInternal, field.getName(), typeNameInternal);
                mv.visitInsn(returnValueInstruction);
            }
            if (hasAnyBadTypeLabel) {
                mv.visitLabel(labelForInvalidTypes);
                mv.visitFrame(3, 0, null, 0, null);
                FieldAccess.insertThrowExceptionForFieldType(mv, primitiveType.getClassName());
            }
            mv.visitLabel(defaultLabel);
            mv.visitFrame(3, 0, null, 0, null);
        }
        mv = FieldAccess.insertThrowExceptionForFieldNotFound(mv);
        mv.visitMaxs(maxStack, 3);
        mv.visitEnd();
    }

    private static AsmMethodVisitor insertThrowExceptionForFieldNotFound(AsmMethodVisitor mv) {
        mv.visitTypeInsn(187, "java/lang/IllegalArgumentException");
        mv.visitInsn(89);
        mv.visitTypeInsn(187, "java/lang/StringBuilder");
        mv.visitInsn(89);
        mv.visitLdcInsn("Field not found: ");
        mv.visitMethodInsn(183, "java/lang/StringBuilder", "<init>", "(Ljava/lang/String;)V", false);
        mv.visitVarInsn(21, 2);
        mv.visitMethodInsn(182, "java/lang/StringBuilder", "append", "(I)Ljava/lang/StringBuilder;", false);
        mv.visitMethodInsn(182, "java/lang/StringBuilder", "toString", "()Ljava/lang/String;", false);
        mv.visitMethodInsn(183, "java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V", false);
        mv.visitInsn(191);
        return mv;
    }

    private static AsmMethodVisitor insertThrowExceptionForFieldType(AsmMethodVisitor mv, String fieldType) {
        mv.visitTypeInsn(187, "java/lang/IllegalArgumentException");
        mv.visitInsn(89);
        mv.visitTypeInsn(187, "java/lang/StringBuilder");
        mv.visitInsn(89);
        mv.visitLdcInsn("Field not declared as " + fieldType + ": ");
        mv.visitMethodInsn(183, "java/lang/StringBuilder", "<init>", "(Ljava/lang/String;)V", false);
        mv.visitVarInsn(21, 2);
        mv.visitMethodInsn(182, "java/lang/StringBuilder", "append", "(I)Ljava/lang/StringBuilder;", false);
        mv.visitMethodInsn(182, "java/lang/StringBuilder", "toString", "()Ljava/lang/String;", false);
        mv.visitMethodInsn(183, "java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V", false);
        mv.visitInsn(191);
        return mv;
    }
}
