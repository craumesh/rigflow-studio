package com.ownProject.rigflow.editor.geometry;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;

public final class PolygonLoop {
    public FloatArray vertices;
    public KdFloatTree kdTree;

    public void buildKdTree() {
        float[] items = this.vertices.items;
        int count = this.vertices.size;
        Array<KdFloatTreePoint> points = new Array<>(true, count >> 1, KdFloatTreePoint[]::new);
        points.size = count >> 1;
        Object[] pointItems = points.items;
        int index = 0;
        int pointIndex = 0;
        while (index < count) {
            pointItems[pointIndex] = new KdFloatTreePoint(items[index], items[index + 1], index);
            index += 2;
            ++pointIndex;
        }
        this.kdTree = KdFloatTree.build(points);
    }
}

