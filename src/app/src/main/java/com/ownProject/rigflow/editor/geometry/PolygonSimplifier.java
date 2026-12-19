package com.ownProject.rigflow.editor.geometry;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.utils.BinaryHeapNode;

public final class PolygonSimplifier {
    public static FloatArray simplify(FloatArray polygon, float tolerance) {
        BinaryHeap heap = new BinaryHeap(polygon.size, false);
        PolygonSimplifier.buildVertexRing(heap, polygon);
        float maxRemovedArea = 0.0f;
        Array<BinaryHeapNode> skipped = new Array<>();
        while (heap.size > 3) {
            Vertex vertex = (Vertex)heap.pop();
            float area = vertex.value;
            if (area < maxRemovedArea) {
                area = maxRemovedArea;
            } else {
                maxRemovedArea = area;
            }
            if (area > tolerance) break;
            if (PolygonSimplifier.isRemovalBlocked(vertex, vertex.prev, vertex.next, null, true)) {
                skipped.add(vertex);
                continue;
            }
            while (skipped.size > 0) {
                heap.add(skipped.pop());
            }
            vertex.prev.next = vertex.next;
            vertex.next.prev = vertex.prev;
            heap.setValue(vertex.prev, vertex.prev.computeArea());
            heap.setValue(vertex.next, vertex.next.computeArea());
        }
        return ((Vertex)heap.peek()).toPolygon();
    }

    public static FloatArray simplifyToCount(FloatArray polygon, int targetCount, SegmentQuadTree segmentTree, boolean checkOrientation) {
        if (targetCount < 3) {
            throw new IllegalArgumentException("count must be >= 3: " + targetCount);
        }
        BinaryHeap heap = new BinaryHeap(polygon.size, false);
        PolygonSimplifier.buildVertexRing(heap, polygon);
        Array<BinaryHeapNode> skipped = new Array<>();
        while (heap.size > targetCount) {
            Vertex poppedVertex = (Vertex)heap.pop();
            if (PolygonSimplifier.isRemovalBlocked(poppedVertex, poppedVertex.prev, poppedVertex.next, segmentTree, checkOrientation)) {
                skipped.add(poppedVertex);
                continue;
            }
            while (skipped.size > 0) {
                heap.add(skipped.pop());
            }
            poppedVertex.prev.next = poppedVertex.next;
            poppedVertex.next.prev = poppedVertex.prev;
            heap.setValue(poppedVertex.prev, poppedVertex.prev.computeArea());
            heap.setValue(poppedVertex.next, poppedVertex.next.computeArea());
        }
        return ((Vertex)heap.peek()).toPolygon();
    }

    private static boolean isRemovalBlocked(Vertex vertex, Vertex prev, Vertex next, SegmentQuadTree segmentTree, boolean checkOrientation) {
        float prevX = prev.x;
        float prevY = prev.y;
        float nextX = next.x;
        float nextY = next.y;
        if (checkOrientation && PolygonGeometry.isClockwise(prevX, prevY, nextX, nextY, vertex.x, vertex.y)) {
            return true;
        }
        if (segmentTree != null) {
            if (segmentTree.containsSegment(prevX, prevY, vertex.x, vertex.y)) {
                return true;
            }
            if (segmentTree.containsSegment(nextX, nextY, vertex.x, vertex.y)) {
                return true;
            }
            if (segmentTree.intersects(prevX, prevY, nextX, nextY)) {
                return true;
            }
        }
        while (next.next != prev) {
            if (PolygonGeometry.segmentsIntersect(prevX, prevY, nextX, nextY, next.x, next.y, next.next.x, next.next.y)) {
                return true;
            }
            next = next.next;
        }
        return false;
    }

    private static Vertex buildVertexRing(BinaryHeap heap, FloatArray polygon) {
        Vertex first = null;
        Vertex last = null;
        float[] items = polygon.items;
        int count = polygon.size;
        for (int j = 0; j < count; j += 2) {
            Vertex vertex = new Vertex(items[j], items[j + 1]);
            vertex.prev = last;
            last = vertex;
            if (first != null) continue;
            first = vertex;
        }
        first.prev = last;
        while (last.next == null) {
            last.next = first;
            Vertex current = last;
            heap.addWithValue(current, current.computeArea());
            first = first.prev;
            last = last.prev;
        }
        return first;
    }

    static final class Vertex extends BinaryHeapNode {
        public final float x;
        public final float y;
        public Vertex prev;
        public Vertex next;

        public Vertex(float vertexX, float vertexY) {
            super(0.0f);
            this.x = vertexX;
            this.y = vertexY;
        }

        public float computeArea() {
            return PolygonTriangulator.triangleArea(this.prev.x, this.prev.y, this.x, this.y, this.next.x, this.next.y);
        }

        public FloatArray toPolygon() {
            FloatArray polygon = new FloatArray(128);
            Vertex vertex = this;
            do {
                polygon.add(vertex.x, vertex.y);
                vertex = vertex.next;
            } while (vertex != this);
            return polygon;
        }
    }
}
