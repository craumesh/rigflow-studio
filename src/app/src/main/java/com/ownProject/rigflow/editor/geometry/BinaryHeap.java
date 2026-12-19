package com.ownProject.rigflow.editor.geometry;

import com.badlogic.gdx.utils.CharArray;
import com.ownProject.rigflow.editor.utils.BinaryHeapNode;

public final class BinaryHeap {
    public int size;
    private BinaryHeapNode[] nodes;
    private final boolean isMaxHeap;

    public BinaryHeap(int capacity, boolean maxHeap) {
        this.isMaxHeap = maxHeap;
        this.nodes = new BinaryHeapNode[capacity];
    }

    public BinaryHeapNode add(BinaryHeapNode node) {
        if (this.size == this.nodes.length) {
            BinaryHeapNode[] newNodes = new BinaryHeapNode[this.size << 1];
            System.arraycopy(this.nodes, 0, newNodes, 0, this.size);
            this.nodes = newNodes;
        }
        node.index = this.size;
        this.nodes[this.size] = node;
        this.siftUp(this.size++);
        return node;
    }

    public BinaryHeapNode addWithValue(BinaryHeapNode node, float nodeValue) {
        node.value = nodeValue;
        return this.add(node);
    }

    public BinaryHeapNode peek() {
        if (this.size == 0) {
            throw new IllegalStateException("The heap is empty.");
        }
        return this.nodes[0];
    }

    public BinaryHeapNode pop() {
        BinaryHeapNode[] heapNodes = this.nodes;
        BinaryHeapNode removed = heapNodes[0];
        heapNodes[0] = heapNodes[--this.size];
        heapNodes[this.size] = null;
        if (this.size > 0) {
            this.siftDown(0);
        }
        return removed;
    }

    public void setValue(BinaryHeapNode node, float newValue) {
        float oldValue = node.value;
        node.value = newValue;
        if (newValue < oldValue ^ this.isMaxHeap) {
            this.siftUp(node.index);
        } else {
            this.siftDown(node.index);
        }
    }

    private void siftUp(int index) {
        BinaryHeapNode[] heapNodes = this.nodes;
        BinaryHeapNode node = this.nodes[index];
        float nodeValue = node.value;
        while (index > 0) {
            int parentIndex = index - 1 >> 1;
            BinaryHeapNode parent = heapNodes[parentIndex];
            if (!(nodeValue < parent.value ^ this.isMaxHeap)) break;
            heapNodes[index] = parent;
            parent.index = index;
            index = parentIndex;
        }
        heapNodes[index] = node;
        node.index = index;
    }

    private void siftDown(int index) {
        BinaryHeapNode[] heapNodes = this.nodes;
        int heapSize = this.size;
        BinaryHeapNode node = heapNodes[index];
        float nodeValue = node.value;
        int leftIndex;
        while ((leftIndex = 1 + (index << 1)) < heapSize) {
            int rightIndex = leftIndex + 1;
            BinaryHeapNode leftNode = heapNodes[leftIndex];
            float leftValue = leftNode.value;
            BinaryHeapNode rightNode;
            float rightValue;
            if (rightIndex >= heapSize) {
                rightNode = null;
                rightValue = this.isMaxHeap ? -Float.MAX_VALUE : Float.MAX_VALUE;
            } else {
                rightNode = heapNodes[rightIndex];
                rightValue = rightNode.value;
            }
            if (leftValue < rightValue ^ this.isMaxHeap) {
                if (leftValue == nodeValue || leftValue > nodeValue ^ this.isMaxHeap) break;
                heapNodes[index] = leftNode;
                leftNode.index = index;
                index = leftIndex;
                continue;
            }
            if (rightValue == nodeValue || rightValue > nodeValue ^ this.isMaxHeap) break;
            heapNodes[index] = rightNode;
            rightNode.index = index;
            index = rightIndex;
        }
        heapNodes[index] = node;
        node.index = index;
    }

    public boolean equals(Object other) {
        if (!(other instanceof BinaryHeap)) {
            return false;
        }
        BinaryHeap polygonSimplifierArraycopyHelper = (BinaryHeap)other;
        if (polygonSimplifierArraycopyHelper.size != this.size) {
            return false;
        }
        BinaryHeapNode[] heapNodes = this.nodes;
        BinaryHeapNode[] nodes = polygonSimplifierArraycopyHelper.nodes;
        int heapSize = this.size;
        for (int j = 0; j < heapSize; ++j) {
            if (heapNodes[j].value == nodes[j].value) continue;
            return false;
        }
        return true;
    }

    public int hashCode() {
        int hash = 1;
        int heapSize = this.size;
        for (int j = 0; j < heapSize; ++j) {
            hash = hash * 31 + Float.floatToIntBits(this.nodes[j].value);
        }
        return hash;
    }

    public String toString() {
        if (this.size == 0) {
            return "[]";
        }
        BinaryHeapNode[] heapNodes = this.nodes;
        CharArray buffer = new CharArray(32);
        char bracket = '[';
        buffer.append(bracket);
        buffer.append(heapNodes[0].value);
        for (int j = 1; j < this.size; ++j) {
            String separator = ", ";
            buffer.append(separator);
            buffer.append(heapNodes[j].value);
        }
        bracket = ']';
        buffer.append(bracket);
        return buffer.toString();
    }
}

