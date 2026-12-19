package com.ownProject.rigflow.editor.lib.kryo;

public final class KryoUtil {
    public static Class getWrapperClass(Class cls) {
        if (cls == Integer.TYPE) {
            return Integer.class;
        }
        if (cls == Float.TYPE) {
            return Float.class;
        }
        if (cls == Boolean.TYPE) {
            return Boolean.class;
        }
        if (cls == Long.TYPE) {
            return Long.class;
        }
        if (cls == Byte.TYPE) {
            return Byte.class;
        }
        if (cls == Character.TYPE) {
            return Character.class;
        }
        if (cls == Short.TYPE) {
            return Short.class;
        }
        return Double.class;
    }

    public static boolean isWrapperClass(Class cls) {
        return cls == Integer.class || cls == Float.class || cls == Boolean.class || cls == Long.class || cls == Byte.class || cls == Character.class || cls == Short.class || cls == Double.class;
    }

    public static String className(Class cls) {
        if (cls.isArray()) {
            Class elementClass = KryoUtil.getElementClass(cls);
            StringBuilder stringBuilder = new StringBuilder(16);
            int dimensions = KryoUtil.getDimensionCount(cls);
            for (int j = 0; j < dimensions; ++j) {
                stringBuilder.append("[]");
            }
            return KryoUtil.className(elementClass) + stringBuilder;
        }
        if (cls.isPrimitive() || cls == Object.class || cls == Boolean.class || cls == Byte.class || cls == Character.class || cls == Short.class || cls == Integer.class || cls == Long.class || cls == Float.class || cls == Double.class || cls == String.class) {
            return cls.getSimpleName();
        }
        return cls.getName();
    }

    private static int getDimensionCount(Class cls) {
        int count = 0;
        for (cls = cls.getComponentType(); cls != null; cls = cls.getComponentType()) {
            ++count;
        }
        return count;
    }

    public static Class getElementClass(Class cls) {
        while (cls.getComponentType() != null) {
            cls = cls.getComponentType();
        }
        return cls;
    }
}

