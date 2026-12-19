package com.ownProject.rigflow.editor.utils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedMap;

public final class IndexedMultiMap<K, V> extends KeyedObjectSet<K, V> {
    public IndexedMultiMap() {
        super(new OrderedMap<>());
    }

    public Array<K> orderedKeys() {
        return ((OrderedMap<K, Array<V>>)this.entryMap).orderedKeys();
    }
}
