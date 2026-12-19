package com.ownProject.rigflow.editor.lib.poly2tri;

import java.util.ArrayList;

public abstract class DelaunayPoint extends DelaunayPointBase {
    public ArrayList<DelaunaySweepConstraint> edges;

    public String toString() {
        return "[" + this.getX() + "," + this.getY() + "]";
    }

    public abstract double getX();

    public abstract double getY();

    public final ArrayList<DelaunaySweepConstraint> getEdges() {
        return this.edges;
    }

    public boolean equals(Object other) {
        if (other instanceof DelaunayPoint) {
            DelaunayPoint delaunayPoint = (DelaunayPoint)other;
            return this.getX() == delaunayPoint.getX() && this.getY() == delaunayPoint.getY();
        }
        return super.equals(other);
    }

    public int hashCode() {
        long bits = Double.doubleToLongBits(this.getX());
        return (int)(bits ^= Double.doubleToLongBits(this.getY()) * 31L) ^ (int)(bits >> 32);
    }
}

