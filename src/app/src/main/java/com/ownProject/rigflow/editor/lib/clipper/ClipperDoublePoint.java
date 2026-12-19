package com.ownProject.rigflow.editor.lib.clipper;

public final class ClipperDoublePoint extends ClipperPoint {
    public ClipperDoublePoint() {
        this(0.0, 0.0);
    }

    public ClipperDoublePoint(double x, double y) {
        this(x, y, 0.0);
    }

    public ClipperDoublePoint(double x, double y, double z) {
        super(x, y, z);
    }

    public ClipperDoublePoint(ClipperDoublePoint other) {
        super(other);
    }

    public double getX() {
        return (Double)this.x;
    }

    public double getY() {
        return (Double)this.y;
    }
}

