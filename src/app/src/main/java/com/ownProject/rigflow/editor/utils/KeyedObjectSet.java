package com.ownProject.rigflow.editor.utils;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import java.util.Iterator;

public class KeyedObjectSet<K, V> implements Iterable<Entry<K, Array<V>>> {
    public final ObjectMap<K, Array<V>> entryMap;

    public KeyedObjectSet() {
        this.entryMap = new ObjectMap<>();
    }

    KeyedObjectSet(ObjectMap<K, Array<V>> objectMap) {
        this.entryMap = objectMap;
    }

    public final void add(K key, V value) {
        Array<V> values = this.entryMap.get(key);
        if (values == null) {
            values = new Array<>();
            this.entryMap.put(key, values);
        }
        values.add(value);
    }

    public final void clear(int maximumCapacity) {
        this.entryMap.clear(maximumCapacity);
    }

    public Iterator<Entry<K, Array<V>>> iterator() {
        return this.entryMap.entries();
    }
}
