package com.ownProject.rigflow.editor.lib.poly2tri;

public final class DelaunayAdvancingFrontNode {
    protected DelaunayAdvancingFrontNode next = null;
    protected DelaunayAdvancingFrontNode prev = null;
    protected final double x;
    protected final DelaunayPoint point;
    protected DelaunayTriangle triangle;

    public DelaunayAdvancingFrontNode(DelaunayPoint point) {
        this.point = point;
        this.x = point.getX();
    }

    public DelaunayPoint getPoint() {
        return this.point;
    }

    public boolean hasNext() {
        return this.next != null;
    }

    public boolean hasPrevious() {
        return this.prev != null;
    }
}

