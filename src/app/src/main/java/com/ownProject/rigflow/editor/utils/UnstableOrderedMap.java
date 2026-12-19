package com.ownProject.rigflow.editor.utils;
import com.badlogic.gdx.utils.OrderedMap;

/** An OrderedMap (equals and hashCode) whose removal moves the last entry into the gap, so removing changes the order. */
public final class UnstableOrderedMap<K, V> extends OrderedMap<K, V> {
    private UnstableOrderedMap(int initialCapacity) {
        super(initialCapacity, 0.8f);
        this.orderedKeys().ordered = false;
    }

    public UnstableOrderedMap() {
        this(51);
    }
}

