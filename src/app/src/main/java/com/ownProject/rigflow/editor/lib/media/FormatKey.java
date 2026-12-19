package com.ownProject.rigflow.editor.lib.media;

import java.io.Serializable;

public final class FormatKey implements Serializable, Comparable {
    private String key;
    private String name;
    Class<?> valueClass;

    public FormatKey(String key, Class<?> valueClass) {
        this(key, key, valueClass);
    }

    public FormatKey(String key, String name, Class<?> valueClass) {
        this.key = key;
        this.name = name;
        this.valueClass = valueClass;
    }

    public String toString() {
        return this.key;
    }

    public boolean isAssignable(Object value) {
        return this.valueClass.isInstance(value);
    }

    public int compareTo(Object otherObj) {
        FormatKey other = (FormatKey)otherObj;
        return this.key.compareTo(other.key);
    }
}

