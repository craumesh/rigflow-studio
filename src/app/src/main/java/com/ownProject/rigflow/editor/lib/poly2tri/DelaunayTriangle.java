package com.ownProject.rigflow.editor.lib.poly2tri;

import com.ownProject.rigflow.editor.lib.slf4j.Slf4jLoggerFactory;

public class DelaunayTriangle {
    private static final Logger logger = Slf4jLoggerFactory.getLogger(DelaunayTriangle.class);
    public final DelaunayTriangle[] neighbors = new DelaunayTriangle[3];
    public final boolean[] constrainedEdges = new boolean[3];
    public final boolean[] delaunayEdges = new boolean[3];
    private boolean interior = false;
    public final DelaunayPoint[] points = new DelaunayPoint[3];

    public DelaunayTriangle(DelaunayPoint first, DelaunayPoint second, DelaunayPoint third) {
        this.points[0] = first;
        this.points[1] = second;
        this.points[2] = third;
    }

    public final int indexOf(DelaunayPoint point) {
        if (point == this.points[0]) {
            return 0;
        }
        if (point == this.points[1]) {
            return 1;
        }
        if (point == this.points[2]) {
            return 2;
        }
        throw new RuntimeException("Calling index with a point that doesn't exist in triangle");
    }

    public final boolean contains(DelaunayPoint point) {
        return point == this.points[0] || point == this.points[1] || point == this.points[2];
    }

    public final boolean contains(DelaunayPoint first, DelaunayPoint second) {
        return this.contains(first) && this.contains(second);
    }

    private void markNeighbor(DelaunayPoint first, DelaunayPoint second, DelaunayTriangle triangle) {
        if (first == this.points[2] && second == this.points[1] || first == this.points[1] && second == this.points[2]) {
            this.neighbors[0] = triangle;
        } else if (first == this.points[0] && second == this.points[2] || first == this.points[2] && second == this.points[0]) {
            this.neighbors[1] = triangle;
        } else if (first == this.points[0] && second == this.points[1] || first == this.points[1] && second == this.points[0]) {
            this.neighbors[2] = triangle;
        } else {
            logger.error("Neighbor error, please report!");
        }
    }

    public final void markNeighbor(DelaunayTriangle triangle) {
        if (triangle.contains(this.points[1], this.points[2])) {
            this.neighbors[0] = triangle;
            triangle.markNeighbor(this.points[1], this.points[2], this);
        } else if (triangle.contains(this.points[0], this.points[2])) {
            this.neighbors[1] = triangle;
            triangle.markNeighbor(this.points[0], this.points[2], this);
        } else if (triangle.contains(this.points[0], this.points[1])) {
            this.neighbors[2] = triangle;
            triangle.markNeighbor(this.points[0], this.points[1], this);
        } else {
            logger.error("markNeighbor failed");
        }
    }

    public final void clearNeighbors() {
        this.neighbors[2] = null;
        this.neighbors[1] = null;
        this.neighbors[0] = null;
    }

    public final void clear() {
        int i = 0;
        while (i < 3) {
            DelaunayTriangle neighbor = this.neighbors[i];
            if (neighbor != null) {
                if (neighbor.neighbors[0] == this) {
                    neighbor.neighbors[0] = null;
                } else if (neighbor.neighbors[1] == this) {
                    neighbor.neighbors[1] = null;
                } else {
                    neighbor.neighbors[2] = null;
                }
            }
            ++i;
        }
        this.clearNeighbors();
        this.points[2] = null;
        this.points[1] = null;
        this.points[0] = null;
    }

    public final DelaunayPoint oppositePoint(DelaunayTriangle triangle, DelaunayPoint point) {
        assert triangle != this : "self-pointer error";
        return this.pointCw(triangle.pointCw(point));
    }

    public final DelaunayTriangle neighborCw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.neighbors[1];
        }
        if (point == this.points[1]) {
            return this.neighbors[2];
        }
        return this.neighbors[0];
    }

    public final DelaunayTriangle neighborCcw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.neighbors[2];
        }
        if (point == this.points[1]) {
            return this.neighbors[0];
        }
        return this.neighbors[1];
    }

    public final DelaunayTriangle neighborAcross(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.neighbors[0];
        }
        if (point == this.points[1]) {
            return this.neighbors[1];
        }
        return this.neighbors[2];
    }

    public final DelaunayPoint pointCcw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.points[1];
        }
        if (point == this.points[1]) {
            return this.points[2];
        }
        if (point == this.points[2]) {
            return this.points[0];
        }
        logger.error("point location error");
        throw new RuntimeException("[FIXME] point location error");
    }

    public final DelaunayPoint pointCw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.points[2];
        }
        if (point == this.points[1]) {
            return this.points[0];
        }
        if (point == this.points[2]) {
            return this.points[1];
        }
        logger.error("point location error");
        throw new RuntimeException("[FIXME] point location error");
    }

    public final void legalize(DelaunayPoint oldPoint, DelaunayPoint newPoint) {
        if (oldPoint == this.points[0]) {
            this.points[1] = this.points[0];
            this.points[0] = this.points[2];
            this.points[2] = newPoint;
        } else if (oldPoint == this.points[1]) {
            this.points[2] = this.points[1];
            this.points[1] = this.points[0];
            this.points[0] = newPoint;
        } else if (oldPoint == this.points[2]) {
            this.points[0] = this.points[2];
            this.points[2] = this.points[1];
            this.points[1] = newPoint;
        } else {
            logger.error("legalization error");
            throw new RuntimeException("legalization bug");
        }
    }

    public final void markConstrainedEdge(DelaunayPoint first, DelaunayPoint second) {
        if (second == this.points[0] && first == this.points[1] || second == this.points[1] && first == this.points[0]) {
            this.constrainedEdges[2] = true;
        } else if (second == this.points[0] && first == this.points[2] || second == this.points[2] && first == this.points[0]) {
            this.constrainedEdges[1] = true;
        } else if (second == this.points[1] && first == this.points[2] || second == this.points[2] && first == this.points[1]) {
            this.constrainedEdges[0] = true;
        }
    }

    public final int edgeIndex(DelaunayPoint first, DelaunayPoint second) {
        if (this.points[0] == first) {
            if (this.points[1] == second) {
                return 2;
            }
            if (this.points[2] == second) {
                return 1;
            }
        } else if (this.points[1] == first) {
            if (this.points[2] == second) {
                return 0;
            }
            if (this.points[0] == second) {
                return 2;
            }
        } else if (this.points[2] == first) {
            if (this.points[0] == second) {
                return 1;
            }
            if (this.points[1] == second) {
                return 0;
            }
        }
        return -1;
    }

    public final boolean getConstrainedEdgeCcw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.constrainedEdges[2];
        }
        if (point == this.points[1]) {
            return this.constrainedEdges[0];
        }
        return this.constrainedEdges[1];
    }

    public final boolean getConstrainedEdgeCw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.constrainedEdges[1];
        }
        if (point == this.points[1]) {
            return this.constrainedEdges[2];
        }
        return this.constrainedEdges[0];
    }

    public final boolean getConstrainedEdgeAcross(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.constrainedEdges[0];
        }
        if (point == this.points[1]) {
            return this.constrainedEdges[1];
        }
        return this.constrainedEdges[2];
    }

    public final void setConstrainedEdgeCcw(DelaunayPoint point, boolean constrained) {
        if (point == this.points[0]) {
            this.constrainedEdges[2] = constrained;
        } else if (point == this.points[1]) {
            this.constrainedEdges[0] = constrained;
        } else {
            this.constrainedEdges[1] = constrained;
        }
    }

    public final void setConstrainedEdgeCw(DelaunayPoint point, boolean constrained) {
        if (point == this.points[0]) {
            this.constrainedEdges[1] = constrained;
        } else if (point == this.points[1]) {
            this.constrainedEdges[2] = constrained;
        } else {
            this.constrainedEdges[0] = constrained;
        }
    }

    public final boolean getDelaunayEdgeCcw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.delaunayEdges[2];
        }
        if (point == this.points[1]) {
            return this.delaunayEdges[0];
        }
        return this.delaunayEdges[1];
    }

    public final boolean getDelaunayEdgeCw(DelaunayPoint point) {
        if (point == this.points[0]) {
            return this.delaunayEdges[1];
        }
        if (point == this.points[1]) {
            return this.delaunayEdges[2];
        }
        return this.delaunayEdges[0];
    }

    public final void setDelaunayEdgeCcw(DelaunayPoint point, boolean isDelaunay) {
        if (point == this.points[0]) {
            this.delaunayEdges[2] = isDelaunay;
        } else if (point == this.points[1]) {
            this.delaunayEdges[0] = isDelaunay;
        } else {
            this.delaunayEdges[1] = isDelaunay;
        }
    }

    public final void setDelaunayEdgeCw(DelaunayPoint point, boolean isDelaunay) {
        if (point == this.points[0]) {
            this.delaunayEdges[1] = isDelaunay;
        } else if (point == this.points[1]) {
            this.delaunayEdges[2] = isDelaunay;
        } else {
            this.delaunayEdges[0] = isDelaunay;
        }
    }

    public final void clearDelaunayEdges() {
        this.delaunayEdges[0] = false;
        this.delaunayEdges[1] = false;
        this.delaunayEdges[2] = false;
    }

    public final boolean isInterior() {
        return this.interior;
    }

    public final void setInterior(boolean interior) {
        this.interior = interior;
    }
}

