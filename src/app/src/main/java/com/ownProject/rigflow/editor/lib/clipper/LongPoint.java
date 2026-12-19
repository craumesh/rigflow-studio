package com.ownProject.rigflow.editor.lib.clipper;

public final class LongPoint {
    public long x;
    public long y;
    public long z;

    public static double getDeltaX(LongPoint pt1, LongPoint pt2) {
        if (pt1.y == pt2.y) {
            return -3.4E38;
        }
        return (double)(pt2.x - pt1.x) / (double)(pt2.y - pt1.y);
    }

    public LongPoint() {
        this(0L, 0L);
    }

    public LongPoint(long x, long y) {
        this(x, y, 0L);
    }

    public LongPoint(long x, long y, long z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public LongPoint(LongPoint other) {
        this.x = other.x;
        this.y = other.y;
        this.z = other.z;
    }

    public void set(LongPoint other) {
        this.x = other.x;
        this.y = other.y;
        this.z = other.z;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || this.getClass() != other.getClass()) {
            return false;
        }
        LongPoint longPoint = (LongPoint)other;
        return this.x == longPoint.x && this.y == longPoint.y;
    }

    public int hashCode() {
        return 31 * Long.hashCode(this.x) + Long.hashCode(this.y);
    }

    public String toString() {
        return "Point [x=" + this.x + ", y=" + this.y + ", z=" + this.z + "]";
    }
}

