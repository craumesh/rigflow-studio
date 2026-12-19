package com.ownProject.rigflow.editor.lib.clipper;

import java.util.Comparator;

public abstract class ClipperPoint {
    private static final ClipperNumberComparator numberComparator = new ClipperNumberComparator();
    protected Number x;
    protected Number y;
    private Number z;

    static ClipperDoublePoint getUnitNormal(LongPoint pt1, LongPoint pt2) {
        double dx = pt2.x - pt1.x;
        double dy = pt2.y - pt1.y;
        if (dx == 0.0 && dy == 0.0) {
            return new ClipperDoublePoint();
        }
        double lengthX = dx;
        double lengthY = dy;
        double invLength = 1.0 / Math.sqrt(lengthX * lengthX + lengthY * lengthY);
        return new ClipperDoublePoint(dy *= invLength, -(dx *= invLength));
    }

    protected static boolean isPt2BetweenPt1AndPt3(LongPoint pt1, LongPoint pt2, LongPoint pt3) {
        if (pt1.equals(pt3) || pt1.equals(pt2) || pt3.equals(pt2)) {
            return false;
        }
        if (pt1.x != pt3.x) {
            return pt2.x > pt1.x == pt2.x < pt3.x;
        }
        return pt2.y > pt1.y == pt2.y < pt3.y;
    }

    protected static boolean slopesEqual(LongPoint pt1, LongPoint pt2, LongPoint pt3) {
        return (pt1.y - pt2.y) * (pt2.x - pt3.x) - (pt1.x - pt2.x) * (pt2.y - pt3.y) == 0L;
    }

    protected static boolean slopesEqualSegments(LongPoint pt1, LongPoint pt2, LongPoint pt3, LongPoint pt4) {
        return (pt1.y - pt2.y) * (pt3.x - pt4.x) - (pt1.x - pt2.x) * (pt3.y - pt4.y) == 0L;
    }

    protected ClipperPoint(ClipperPoint other) {
        this(other.x, other.y, other.z);
    }

    protected ClipperPoint(Number xValue, Number yValue, Number zValue) {
        this.x = xValue;
        this.y = yValue;
        this.z = zValue;
    }

    public boolean equals(Object other) {
        if (other == null) {
            return false;
        }
        if (other instanceof ClipperPoint) {
            ClipperPoint clipperPoint = (ClipperPoint)other;
            return numberComparator.compare(this.x, clipperPoint.x) == 0 && numberComparator.compare(this.y, clipperPoint.y) == 0;
        }
        return false;
    }

    public String toString() {
        return "Point [x=" + this.x + ", y=" + this.y + ", z=" + this.z + "]";
    }

    static final class ClipperNumberComparator implements Comparator<Number> {
        @Override
        public int compare(Number first, Number second) {
            return ((Comparable)first).compareTo(second);
        }
    }
}
