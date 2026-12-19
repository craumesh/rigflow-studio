package com.ownProject.rigflow.editor.utils;

public class BinaryHeapNode {
    public float value;
    public int index;

    public BinaryHeapNode(float initialValue) {
        this.value = initialValue;
    }

    public String toString() {
        return Float.toString(this.value);
    }
}

