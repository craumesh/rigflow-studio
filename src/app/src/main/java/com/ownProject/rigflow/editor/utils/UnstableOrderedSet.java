package com.ownProject.rigflow.editor.utils;
import com.badlogic.gdx.utils.OrderedSet;

/** An OrderedSet (equals and hashCode) whose removal moves the last item into the gap, so removing changes the order. */
public final class UnstableOrderedSet<T> extends OrderedSet<T> {
    public UnstableOrderedSet(int initialCapacity) {
        super(initialCapacity, 0.8f);
        this.orderedItems().ordered = false;
    }

    public UnstableOrderedSet() {
        this(51);
    }
}

