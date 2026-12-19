package com.ownProject.rigflow.editor.geometry;

public final class GridPoint implements Comparable<GridPoint> {
    public float x;
    public float y;

    public GridPoint(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public String toString() {
        return String.format("(%d,%d)", (int)this.x, (int)this.y);
    }

    public int hashCode() {
        int hash = 1;
        hash = hash * 31 + Float.floatToIntBits(this.x);
        hash = hash * 31 + Float.floatToIntBits(this.y);
        return hash;
    }

    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (this.getClass() != obj.getClass()) {
            return false;
        }
        return this.compareTo((GridPoint)obj) == 0;
    }

    @Override
    public int compareTo(GridPoint other) {
        int result = Float.compare(this.y, other.y);
        return result != 0 ? result : Float.compare(this.x, other.x);
    }
}

