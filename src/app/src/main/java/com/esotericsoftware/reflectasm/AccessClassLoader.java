package com.esotericsoftware.reflectasm;

import java.lang.invoke.MethodHandles;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

class AccessClassLoader extends ClassLoader {
    private static final WeakHashMap<ClassLoader, WeakReference<AccessClassLoader>> accessClassLoaders = new WeakHashMap<ClassLoader, WeakReference<AccessClassLoader>>();
    private static final ClassLoader selfContextParentClassLoader = AccessClassLoader.getParentClassLoader(AccessClassLoader.class);
    private static volatile AccessClassLoader selfContextAccessClassLoader = new AccessClassLoader(selfContextParentClassLoader);

    static AccessClassLoader get(Class<?> type) {
        ClassLoader parent = AccessClassLoader.getParentClassLoader(type);
        if (selfContextParentClassLoader.equals(parent)) {
            if (selfContextAccessClassLoader == null) {
                synchronized (accessClassLoaders) {
                    if (selfContextAccessClassLoader == null) {
                        selfContextAccessClassLoader = new AccessClassLoader(selfContextParentClassLoader);
                    }
                }
            }
            return selfContextAccessClassLoader;
        }
        synchronized (accessClassLoaders) {
            WeakReference<AccessClassLoader> ref = accessClassLoaders.get(parent);
            if (ref != null) {
                AccessClassLoader accessClassLoader = ref.get();
                if (accessClassLoader != null) {
                    return accessClassLoader;
                }
                accessClassLoaders.remove(parent);
            }
            AccessClassLoader accessClassLoader = new AccessClassLoader(parent);
            accessClassLoaders.put(parent, new WeakReference<AccessClassLoader>(accessClassLoader));
            return accessClassLoader;
        }
    }

    private AccessClassLoader(ClassLoader parent) {
        super(parent);
    }

    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.equals(FieldAccess.class.getName())) {
            return FieldAccess.class;
        }
        if (name.equals(MethodAccess.class.getName())) {
            return MethodAccess.class;
        }
        if (name.equals(ConstructorAccess.class.getName())) {
            return ConstructorAccess.class;
        }
        if (name.equals(PublicConstructorAccess.class.getName())) {
            return PublicConstructorAccess.class;
        }
        return super.loadClass(name, resolve);
    }

    /**
     * Defines a generated accessor next to its target type: same class loader and runtime package, so the accessor can
     * reach package-private members. Lookup.defineClass needs no --add-opens between unnamed modules. Targets in named
     * modules (java.*, javax.*) and accessors renamed into another package ("reflectasm." prefix) only use public
     * members and go to this child loader.
     */
    Class<?> defineClass(String name, byte[] bytes, Class<?> type) throws ClassFormatError {
        if (type.getModule().isNamed() || !packageOf(name).equals(type.getPackageName())) {
            return this.defineInChild(name, bytes);
        }
        try {
            return MethodHandles.privateLookupIn(type, MethodHandles.lookup()).defineClass(bytes);
        }
        catch (IllegalAccessException | LinkageError | RuntimeException e) {
            // Package-private members fail later with IllegalAccessError when the accessor is not next to its target,
            // so an unexpected fallback is reported.
            System.err.println("WARNING: reflectasm could not define " + name + " next to its target, using a child loader: " + e);
            return this.defineInChild(name, bytes);
        }
    }

    private Class<?> defineInChild(String name, byte[] bytes) {
        return this.defineClass(name, bytes, 0, bytes.length, this.getClass().getProtectionDomain());
    }

    private static String packageOf(String className) {
        int dot = className.lastIndexOf('.');
        return dot == -1 ? "" : className.substring(0, dot);
    }

    static boolean areInSameRuntimeClassLoader(Class<?> type1, Class<?> type2) {
        if (type1.getPackage() != type2.getPackage()) {
            return false;
        }
        ClassLoader loader1 = type1.getClassLoader();
        ClassLoader loader2 = type2.getClassLoader();
        ClassLoader systemClassLoader = ClassLoader.getSystemClassLoader();
        if (loader1 == null) {
            return loader2 == null || loader2 == systemClassLoader;
        }
        if (loader2 == null) {
            return loader1 == systemClassLoader;
        }
        return loader1 == loader2;
    }

    private static ClassLoader getParentClassLoader(Class<?> type) {
        ClassLoader parent = type.getClassLoader();
        if (parent == null) {
            parent = ClassLoader.getSystemClassLoader();
        }
        return parent;
    }
}
