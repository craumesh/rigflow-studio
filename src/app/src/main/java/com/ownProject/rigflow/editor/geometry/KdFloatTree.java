package com.ownProject.rigflow.editor.geometry;

import com.badlogic.gdx.utils.Array;
import java.util.Arrays;
import java.util.Comparator;

public abstract class KdFloatTree {
    private static final Comparator xComparator = new Comparator() {
        @Override
        public int compare(Object a, Object b) {
            // Orders kd-tree points by x.
            return Float.compare(((KdFloatTreePoint)a).x, ((KdFloatTreePoint)b).x);
        }
    };
    private static final Comparator yComparator = new Comparator() {
        @Override
        public int compare(Object a, Object b) {
            // Orders kd-tree points by y.
            return Float.compare(((KdFloatTreePoint)a).y, ((KdFloatTreePoint)b).y);
        }
    };

    public final void findNearest(float x, float y, KdFloatTreeResult result) {
        result.value = -1.0f;
        result.distanceSquared = Float.MAX_VALUE;
        this.searchNearest(x, y, result);
    }

    abstract void searchNearest(float x, float y, KdFloatTreeResult result);

    public static KdFloatTree build(Array<KdFloatTreePoint> points) {
        if (points.isEmpty()) {
            throw new IllegalArgumentException("points cannot be empty.");
        }
        return KdFloatTree.buildRange(points.items, 0, points.size, true);
    }

    private static KdFloatTree buildRange(Object[] points, int start, int count, boolean splitOnX) {
        if (count == 1) {
            return (KdFloatTreePoint)points[start];
        }
        Arrays.sort(points, start, start + count, splitOnX ? xComparator : yComparator); // split value is median.x when splitOnX
        int half = count / 2;
        KdFloatTreePoint median = (KdFloatTreePoint)points[start + half];
        return new Node(splitOnX, splitOnX ? median.x : median.y, KdFloatTree.buildRange(points, start, half, !splitOnX), KdFloatTree.buildRange(points, start + half, count - half, !splitOnX));
    }

    public static final class Node extends KdFloatTree {
        private final boolean splitOnX;
        private final float splitValue;
        private KdFloatTree left;
        private KdFloatTree right;

        public Node(boolean splitsOnX, float split, KdFloatTree leftTree, KdFloatTree rightTree) {
            this.splitOnX = splitsOnX;
            this.splitValue = split;
            this.left = leftTree;
            this.right = rightTree;
        }

        @Override
         void searchNearest(float x, float y, KdFloatTreeResult result) {
            float delta;
            float coordinate = delta = this.splitOnX ? x : y;
            KdFloatTree farSide;
            if (coordinate <= this.splitValue) {
                this.left.searchNearest(x, y, result);
                farSide = this.right;
            } else {
                this.right.searchNearest(x, y, result);
                farSide = this.left;
            }
            delta = this.splitValue - delta;
            if (delta * delta < result.distanceSquared) {
                farSide.searchNearest(x, y, result);
            }
        }
    }
}
