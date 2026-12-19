package com.ownProject.rigflow.editor.lib.poly2tri;

import com.ownProject.rigflow.editor.lib.slf4j.Slf4jLoggerFactory;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class DelaunaySweepTriangulator extends DelaunayTriangulatorBase {
    private static final Logger logger = Slf4jLoggerFactory.getLogger(DelaunaySweepTriangulator.class);
    private final float alpha = 0.3f;
    protected DelaunayAdvancingFront advancingFront;
    private DelaunayPoint headPoint;
    private DelaunayPoint tailPoint;
    protected DelaunaySweepBasin basin = new DelaunaySweepBasin();
    protected DelaunaySweepEdgeEvent edgeEvent = new DelaunaySweepEdgeEvent();
    private DelaunayPointComparator pointComparator = new DelaunayPointComparator();

    public DelaunaySweepTriangulator() {
        this.clear();
    }

    public final void removeFromList(DelaunayTriangle triangle) {
        this.triangles.remove(triangle);
    }

    protected final void meshClean(DelaunayTriangle triangle) {
        DelaunayTriangle current = triangle;
        if (current != null) {
            ArrayDeque<DelaunayTriangle> queue = new ArrayDeque<DelaunayTriangle>();
            queue.addFirst(current);
            current.setInterior(true);
            while (!queue.isEmpty()) {
                current = queue.removeFirst();
                this.triangulationUnit.addTriangle(current);
                int i = 0;
                while (i < 3) {
                    DelaunayTriangle neighbor;
                    if (!current.constrainedEdges[i] && (neighbor = current.neighbors[i]) != null && !neighbor.isInterior()) {
                        neighbor.setInterior(true);
                        queue.addLast(neighbor);
                    }
                    ++i;
                }
            }
        }
    }

    public final void clear() {
        super.clear();
        this.triangles.clear();
    }

    public final DelaunayAdvancingFrontNode locateNode(DelaunayPoint point) {
        return this.advancingFront.locateNode(point);
    }

    public final void createAdvancingFront() {
        DelaunayTriangle initialTriangle = new DelaunayTriangle(this.points.get(0), this.tailPoint, this.headPoint);
        this.addToList(initialTriangle);
        DelaunayAdvancingFrontNode headNode = new DelaunayAdvancingFrontNode(initialTriangle.points[1]);
        headNode.triangle = initialTriangle;
        DelaunayAdvancingFrontNode middleNode = new DelaunayAdvancingFrontNode(initialTriangle.points[0]);
        middleNode.triangle = initialTriangle;
        DelaunayAdvancingFrontNode tailNode = new DelaunayAdvancingFrontNode(initialTriangle.points[2]);
        this.advancingFront = new DelaunayAdvancingFront(headNode, tailNode);
        this.advancingFront.head.next = middleNode;
        middleNode.next = this.advancingFront.tail;
        middleNode.prev = this.advancingFront.head;
        this.advancingFront.tail.prev = middleNode;
    }

    public final void mapTriangleToNodes(DelaunayTriangle triangle) {
        int i = 0;
        while (i < 3) {
            if (triangle.neighbors[i] == null) {
                DelaunayAdvancingFrontNode node = this.advancingFront.locatePoint(triangle.pointCw(triangle.points[i]));
                if (node != null) {
                    node.triangle = triangle;
                }
            }
            ++i;
        }
    }

    public final void prepareTriangulation(Triangulatable triangulatable) {
        super.prepareTriangulation(triangulatable);
        double minX;
        double maxX = minX = this.points.get(0).getX();
        double minY;
        double maxY = minY = this.points.get(0).getY();
        for (DelaunayPoint point : this.points) {
            if (point.getX() > maxX) {
                maxX = point.getX();
            }
            if (point.getX() < minX) {
                minX = point.getX();
            }
            if (point.getY() > maxY) {
                maxY = point.getY();
            }
            if (!(point.getY() < minY)) continue;
            minY = point.getY();
        }
        double deltaX = 0.3f * (maxX - minX);
        double deltaY = 0.3f * (maxY - minY);
        SimpleDelaunayPoint newHeadPoint = new SimpleDelaunayPoint(maxX + deltaX, minY - deltaY);
        SimpleDelaunayPoint newTailPoint = new SimpleDelaunayPoint(minX - deltaX, minY - deltaY);
        this.headPoint = newHeadPoint;
        this.tailPoint = newTailPoint;
        Collections.sort(this.points, this.pointComparator);
    }

    public final void finalizeTriangulation() {
        this.triangulationUnit.addTriangles((List)this.triangles);
        this.triangles.clear();
    }

    public final TriangulationConstraint newConstraint(DelaunayPoint pointA, DelaunayPoint pointB) {
        return new DelaunaySweepConstraint(pointA, pointB);
    }

    public final TriangulationAlgorithm getAlgorithm() {
        return TriangulationAlgorithm.DTSweep;
    }

    public static final class DelaunayPointComparator implements Comparator {
        public int compare(Object left, Object right) {
            DelaunayPoint rightPoint = (DelaunayPoint)right;
            DelaunayPoint delaunayPoint = (DelaunayPoint)left;
            return delaunayPoint.getY() < rightPoint.getY() ? -1 : (delaunayPoint.getY() > rightPoint.getY() ? 1 : (delaunayPoint.getX() < rightPoint.getX() ? -1 : (delaunayPoint.getX() > rightPoint.getX() ? 1 : 0)));
        }
    }

    static final class DelaunaySweepEdgeEvent {
        DelaunaySweepConstraint constrainedEdge;
        public boolean isRight;
    }
}
