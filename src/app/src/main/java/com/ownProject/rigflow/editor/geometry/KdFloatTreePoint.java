package com.ownProject.rigflow.editor.geometry;
import com.badlogic.gdx.math.Vector2;

public class KdFloatTreePoint extends KdFloatTree {
    public final float x;
    public final float y;
    private float value;

    public KdFloatTreePoint(float x, float y, float pointValue) {
        this.x = x;
        this.y = y;
        this.value = pointValue;
    }

    @Override
    final void searchNearest(float x, float y, KdFloatTreeResult result) {
        float distanceSquared = Vector2.dst2(x, y, this.x, this.y);
        if (distanceSquared < result.distanceSquared) {
            result.distanceSquared = distanceSquared;
            result.value = this.value;
        }
    }

    public String toString() {
        return "KdFloatTree.Point [x=" + this.x + ", y=" + this.y + ", value=" + this.value + "]";
    }
}

