package com.ownProject.rigflow.editor.lib.kryo;

import java.lang.reflect.Constructor;

final class ReflectInstantiator implements ObjectInstantiator {
    private Constructor constructor;
    private Class type;

    ReflectInstantiator(Kryo kryo, Constructor constructor, Class cls) {
        this.constructor = constructor;
        this.type = cls;
    }

    @Override
    public Object newInstance() {
        try {
            return this.constructor.newInstance();
        }
        catch (Throwable e) {
            throw new KryoException("Error constructing instance of class: " + KryoUtil.className(this.type), e);
        }
    }
}

