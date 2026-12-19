package com.ownProject.rigflow.editor.utils;
import com.badlogic.gdx.utils.Array;

public final class SharedObjectList<T> extends Array<T> {
    public SharedObjectList(int capacity) {
        super(capacity);
    }

    @Override
    public void add(T item) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void addAll(Array<? extends T> array) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void addAll(Array<? extends T> array, int start, int count) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void addAll(T... items) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void addAll(T[] items, int start, int count) {
        throw new UnsupportedOperationException();
    }

    @Override
    public T pop() {
        throw new UnsupportedOperationException();
    }

    @Override
    public T[] setSize(int newSize) {
        throw new UnsupportedOperationException();
    }
}

