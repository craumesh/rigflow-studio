package com.ownProject.rigflow.editor.lib.poly2tri;

public class SimpleDelaunayPoint extends DelaunayPoint {
    private double x;
    private double y;

    public SimpleDelaunayPoint(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public final double getX() {
        return this.x;
    }

    public final double getY() {
        return this.y;
    }

    public final void set(double x, double y) {
        this.x = x;
        this.y = y;
    }
}

