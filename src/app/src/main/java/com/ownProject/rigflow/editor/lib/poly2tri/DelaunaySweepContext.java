package com.ownProject.rigflow.editor.lib.poly2tri;

import com.ownProject.rigflow.editor.lib.slf4j.Slf4jLoggerFactory;
import java.util.List;

public class DelaunaySweepContext {
    private static final Logger logger = Slf4jLoggerFactory.getLogger(DelaunaySweepContext.class);

    public static void triangulate(DelaunaySweepTriangulator context) {
        context.createAdvancingFront();
        List<DelaunayPoint> pointList = context.getPoints();
        int pointIndex = 1;
        while (pointIndex < pointList.size()) {
            DelaunayPoint sweepPoint = pointList.get(pointIndex);
            DelaunayAdvancingFrontNode node = context.locateNode(sweepPoint);
            if (context.isDebugEnabled()) {
                ((DelaunaySweepDebugContext)context.getDebugContext()).setActiveNode();
            }
            DelaunayAdvancingFrontNode walkNode = node;
            DelaunayTriangle triangle = new DelaunayTriangle(sweepPoint, walkNode.point, walkNode.next.point);
            triangle.markNeighbor(walkNode.triangle);
            context.addToList(triangle);
            DelaunayAdvancingFrontNode insertedNode = new DelaunayAdvancingFrontNode(sweepPoint);
            insertedNode.next = walkNode.next;
            insertedNode.prev = walkNode;
            walkNode.next.prev = insertedNode;
            walkNode.next = insertedNode;
            if (context.isDebugEnabled()) {
                ((DelaunaySweepDebugContext)context.getDebugContext()).setActiveNode();
            }
            if (!DelaunaySweepContext.legalize(context, triangle)) {
                context.mapTriangleToNodes(triangle);
            }
            if (sweepPoint.getX() <= node.point.getX() + 1.0E-12) {
                DelaunaySweepContext.fill(context, node);
            }
            walkNode = insertedNode.next;
            while (walkNode.hasNext()) {
                if (DelaunaySweepContext.isLargeHole(walkNode)) break;
                DelaunaySweepContext.fill(context, walkNode);
                walkNode = walkNode.next;
            }
            walkNode = insertedNode.prev;
            while (walkNode.hasPrevious()) {
                if (DelaunaySweepContext.isLargeHole(walkNode)) break;
                DelaunaySweepContext.fill(context, walkNode);
                walkNode = walkNode.prev;
            }
            if (insertedNode.hasNext() && insertedNode.next.hasNext()) {
                double dx = insertedNode.point.getX() - insertedNode.next.next.point.getX();
                double dy = insertedNode.point.getY() - insertedNode.next.next.point.getY();
                double angle = Math.atan2(dy, dx);
                if (angle < 2.356194490192345) {
                    context.basin.leftNode = TriangulationUtil.orient2d(insertedNode.point, insertedNode.next.point, insertedNode.next.next.point) == TriangleOrientation.CCW ? insertedNode : insertedNode.next;
                    context.basin.bottomNode = context.basin.leftNode;
                    while (context.basin.bottomNode.hasNext() && context.basin.bottomNode.point.getY() >= context.basin.bottomNode.next.point.getY()) {
                        context.basin.bottomNode = context.basin.bottomNode.next;
                    }
                    if (context.basin.bottomNode != context.basin.leftNode) {
                        context.basin.rightNode = context.basin.bottomNode;
                        while (context.basin.rightNode.hasNext() && context.basin.rightNode.point.getY() < context.basin.rightNode.next.point.getY()) {
                            context.basin.rightNode = context.basin.rightNode.next;
                        }
                        if (context.basin.rightNode != context.basin.bottomNode) {
                            context.basin.width = context.basin.rightNode.getPoint().getX() - context.basin.leftNode.getPoint().getX();
                            context.basin.isLeftHighest = context.basin.leftNode.getPoint().getY() > context.basin.rightNode.getPoint().getY();
                            DelaunaySweepContext.fillBasinRecursive(context, context.basin.bottomNode);
                        }
                    }
                }
            }
            if (sweepPoint.edges != null) {
                for (DelaunaySweepConstraint edge : sweepPoint.edges) {
                    if (context.isDebugEnabled()) {
                        ((DelaunaySweepDebugContext)context.getDebugContext()).setActiveConstraint();
                    }
                    DelaunaySweepContext.edgeEvent(context, edge, insertedNode);
                }
            }
            context.update();
            ++pointIndex;
        }
        if (context.getTriangulationMode() == TriangulationMode.POLYGON) {
            DelaunayTriangle edgeTriangle = context.advancingFront.head.next.triangle;
            DelaunayPoint edgePoint = context.advancingFront.head.next.point;
            while (!edgeTriangle.getConstrainedEdgeCw(edgePoint)) {
                edgeTriangle = edgeTriangle.neighborCcw(edgePoint);
            }
            context.meshClean(edgeTriangle);
        } else {
            DelaunayAdvancingFrontNode firstNode = context.advancingFront.head.next;
            DelaunayAdvancingFrontNode convexNode = firstNode.next;
            DelaunayAdvancingFrontNode baseNode = firstNode;
            while (convexNode != context.advancingFront.tail) {
                if (context.isDebugEnabled()) {
                    ((DelaunaySweepDebugContext)context.getDebugContext()).setActiveNode();
                }
                if (TriangulationUtil.orient2d(baseNode.point, convexNode.point, convexNode.next.point) == TriangleOrientation.CCW) {
                    DelaunaySweepContext.fill(context, convexNode);
                    convexNode = convexNode.next;
                    continue;
                }
                if (baseNode != firstNode && TriangulationUtil.orient2d(baseNode.prev.point, baseNode.point, convexNode.point) == TriangleOrientation.CCW) {
                    DelaunaySweepContext.fill(context, baseNode);
                    baseNode = baseNode.prev;
                    continue;
                }
                baseNode = convexNode;
                convexNode = convexNode.next;
            }
            DelaunayAdvancingFrontNode tailNode = context.advancingFront.tail.prev;
            if (tailNode.triangle.contains(tailNode.next.point) && tailNode.triangle.contains(tailNode.prev.point)) {
                DelaunayTriangle tailOpposite = tailNode.triangle.neighborAcross(tailNode.point);
                DelaunaySweepContext.rotateTrianglePair(tailNode.triangle, tailNode.point, tailOpposite, tailOpposite.oppositePoint(tailNode.triangle, tailNode.point));
                context.mapTriangleToNodes(tailNode.triangle);
                context.mapTriangleToNodes(tailOpposite);
            }
            DelaunayAdvancingFrontNode headNode = context.advancingFront.head.next;
            if (headNode.triangle.contains(headNode.prev.point) && headNode.triangle.contains(headNode.next.point)) {
                DelaunayTriangle headOpposite = headNode.triangle.neighborAcross(headNode.point);
                DelaunaySweepContext.rotateTrianglePair(headNode.triangle, headNode.point, headOpposite, headOpposite.oppositePoint(headNode.triangle, headNode.point));
                context.mapTriangleToNodes(headNode.triangle);
                context.mapTriangleToNodes(headOpposite);
            }
            DelaunayPoint headPoint = context.advancingFront.head.point;
            DelaunayAdvancingFrontNode cleanStartNode = context.advancingFront.tail.prev;
            DelaunayTriangle cleanTriangle = cleanStartNode.triangle;
            DelaunayPoint cleanPoint = cleanStartNode.point;
            cleanStartNode.triangle = null;
            while (true) {
                context.removeFromList(cleanTriangle);
                cleanPoint = cleanTriangle.pointCcw(cleanPoint);
                if (cleanPoint == headPoint) break;
                DelaunayTriangle nextTriangle = cleanTriangle.neighborCcw(cleanPoint);
                cleanTriangle.clear();
                cleanTriangle = nextTriangle;
            }
            DelaunayPoint headNextPoint = context.advancingFront.head.next.point;
            cleanPoint = cleanTriangle.pointCw(context.advancingFront.head.point);
            DelaunayTriangle neighborTriangle = cleanTriangle.neighborCw(context.advancingFront.head.point);
            cleanTriangle.clear();
            cleanTriangle = neighborTriangle;
            while (cleanPoint != headNextPoint) {
                context.removeFromList(cleanTriangle);
                cleanPoint = cleanTriangle.pointCcw(cleanPoint);
                neighborTriangle = cleanTriangle.neighborCcw(cleanPoint);
                cleanTriangle.clear();
                cleanTriangle = neighborTriangle;
            }
            context.advancingFront.head = context.advancingFront.head.next;
            context.advancingFront.head.prev = null;
            context.advancingFront.tail = context.advancingFront.tail.prev;
            context.advancingFront.tail.next = null;
            context.finalizeTriangulation();
        }
        ++context.stepCount;
    }

    private static void edgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        tcx.edgeEvent.constrainedEdge = edge;
        tcx.edgeEvent.isRight = edge.startPoint.getX() > edge.endPoint.getX();
        if (tcx.isDebugEnabled()) {
            ((DelaunaySweepDebugContext)tcx.getDebugContext()).setPrimaryTriangle();
        }
        if (DelaunaySweepContext.isEdgeSideOfTriangle(node.triangle, edge.startPoint, edge.endPoint)) {
            return;
        }
        DelaunaySweepContext.fillEdgeEvent(tcx, edge, node);
        DelaunaySweepContext.edgeEvent(tcx, edge.startPoint, edge.endPoint, node.triangle, edge.endPoint);
    }

    private static void fillEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        if (tcx.edgeEvent.isRight) {
            DelaunaySweepContext.fillRightAboveEdgeEvent(tcx, edge, node);
        } else {
            DelaunaySweepContext.fillLeftAboveEdgeEvent(tcx, edge, node);
        }
    }

    private static void fillRightConcaveEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        do {
            DelaunaySweepContext.fill(tcx, node.next);
        } while (node.next.point != edge.startPoint && TriangulationUtil.orient2d(edge.endPoint, node.next.point, edge.startPoint) == TriangleOrientation.CCW && TriangulationUtil.orient2d(node.point, node.next.point, node.next.next.point) == TriangleOrientation.CCW);
    }

    private static void fillRightConvexEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        while (true) {
            if (TriangulationUtil.orient2d(node.next.point, node.next.next.point, node.next.next.next.point) == TriangleOrientation.CCW) {
                DelaunaySweepContext.fillRightConcaveEdgeEvent(tcx, edge, node.next);
                break;
            }
            if (TriangulationUtil.orient2d(edge.endPoint, node.next.next.point, edge.startPoint) != TriangleOrientation.CCW) break;
            node = node.next;
        }
    }

    private static void fillRightBelowEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        while (true) {
            if (tcx.isDebugEnabled()) {
                ((DelaunaySweepDebugContext)tcx.getDebugContext()).setActiveNode();
            }
            if (!(node.point.getX() < edge.startPoint.getX())) break;
            if (TriangulationUtil.orient2d(node.point, node.next.point, node.next.next.point) == TriangleOrientation.CCW) {
                DelaunaySweepContext.fillRightConcaveEdgeEvent(tcx, edge, node);
                break;
            }
            DelaunaySweepContext.fillRightConvexEdgeEvent(tcx, edge, node);
        }
    }

    private static void fillRightAboveEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        while (node.next.point.getX() < edge.startPoint.getX()) {
            if (tcx.isDebugEnabled()) {
                ((DelaunaySweepDebugContext)tcx.getDebugContext()).setActiveNode();
            }
            TriangleOrientation orientation = TriangulationUtil.orient2d(edge.endPoint, node.next.point, edge.startPoint);
            if (orientation == TriangleOrientation.CCW) {
                DelaunaySweepContext.fillRightBelowEdgeEvent(tcx, edge, node);
                continue;
            }
            node = node.next;
        }
    }

    private static void fillLeftConvexEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        while (true) {
            if (TriangulationUtil.orient2d(node.prev.point, node.prev.prev.point, node.prev.prev.prev.point) == TriangleOrientation.CW) {
                DelaunaySweepContext.fillLeftConcaveEdgeEvent(tcx, edge, node.prev);
                break;
            }
            if (TriangulationUtil.orient2d(edge.endPoint, node.prev.prev.point, edge.startPoint) != TriangleOrientation.CW) break;
            node = node.prev;
        }
    }

    private static void fillLeftConcaveEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        do {
            DelaunaySweepContext.fill(tcx, node.prev);
        } while (node.prev.point != edge.startPoint && TriangulationUtil.orient2d(edge.endPoint, node.prev.point, edge.startPoint) == TriangleOrientation.CW && TriangulationUtil.orient2d(node.point, node.prev.point, node.prev.prev.point) == TriangleOrientation.CW);
    }

    private static void fillLeftBelowEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        while (true) {
            if (tcx.isDebugEnabled()) {
                ((DelaunaySweepDebugContext)tcx.getDebugContext()).setActiveNode();
            }
            if (!(node.point.getX() > edge.startPoint.getX())) break;
            if (TriangulationUtil.orient2d(node.point, node.prev.point, node.prev.prev.point) == TriangleOrientation.CW) {
                DelaunaySweepContext.fillLeftConcaveEdgeEvent(tcx, edge, node);
                break;
            }
            DelaunaySweepContext.fillLeftConvexEdgeEvent(tcx, edge, node);
        }
    }

    private static void fillLeftAboveEdgeEvent(DelaunaySweepTriangulator tcx, DelaunaySweepConstraint edge, DelaunayAdvancingFrontNode node) {
        while (node.prev.point.getX() > edge.startPoint.getX()) {
            if (tcx.isDebugEnabled()) {
                ((DelaunaySweepDebugContext)tcx.getDebugContext()).setActiveNode();
            }
            TriangleOrientation orientation = TriangulationUtil.orient2d(edge.endPoint, node.prev.point, edge.startPoint);
            if (orientation == TriangleOrientation.CW) {
                DelaunaySweepContext.fillLeftBelowEdgeEvent(tcx, edge, node);
                continue;
            }
            node = node.prev;
        }
    }

    private static boolean isEdgeSideOfTriangle(DelaunayTriangle triangle, DelaunayPoint ep, DelaunayPoint eq) {
        int index = triangle.edgeIndex(ep, eq);
        if (index != -1) {
            DelaunayTriangle markedTriangle = triangle;
            markedTriangle.constrainedEdges[index] = true;
            triangle = triangle.neighbors[index];
            if (triangle != null) {
                triangle.markConstrainedEdge(ep, eq);
            }
            return true;
        }
        return false;
    }

    private static void edgeEvent(DelaunaySweepTriangulator tcx, DelaunayPoint ep, DelaunayPoint eq, DelaunayTriangle triangle, DelaunayPoint point) {
        if (tcx.isDebugEnabled()) {
            ((DelaunaySweepDebugContext)tcx.getDebugContext()).setPrimaryTriangle();
        }
        if (DelaunaySweepContext.isEdgeSideOfTriangle(triangle, ep, eq)) {
            return;
        }
        DelaunayPoint adjacentPoint = triangle.pointCcw(point);
        TriangleOrientation ccwOrientation = TriangulationUtil.orient2d(eq, adjacentPoint, ep);
        if (ccwOrientation == TriangleOrientation.Collinear) {
            if (!triangle.contains(eq, adjacentPoint)) {
                throw new DelaunaySweepContextRuntimeException("EdgeEvent - Point on constrained edge not supported yet");
            }
            triangle.markConstrainedEdge(eq, adjacentPoint);
            tcx.edgeEvent.constrainedEdge.endPoint = adjacentPoint;
            triangle = triangle.neighborAcross(point);
            DelaunaySweepContext.edgeEvent(tcx, ep, adjacentPoint, triangle, adjacentPoint);
            if (tcx.isDebugEnabled()) {
                logger.debug("EdgeEvent - Point on constrained edge");
            }
            return;
        }
        adjacentPoint = triangle.pointCw(point);
        TriangleOrientation cwOrientation = TriangulationUtil.orient2d(eq, adjacentPoint, ep);
        if (cwOrientation == TriangleOrientation.Collinear) {
            if (!triangle.contains(eq, adjacentPoint)) {
                throw new DelaunaySweepContextRuntimeException("EdgeEvent - Point on constrained edge not supported yet");
            }
            triangle.markConstrainedEdge(eq, adjacentPoint);
            tcx.edgeEvent.constrainedEdge.endPoint = adjacentPoint;
            triangle = triangle.neighborAcross(point);
            DelaunaySweepContext.edgeEvent(tcx, ep, adjacentPoint, triangle, adjacentPoint);
            if (tcx.isDebugEnabled()) {
                logger.debug("EdgeEvent - Point on constrained edge");
            }
            return;
        }
        if (ccwOrientation == cwOrientation) {
            if (ccwOrientation == TriangleOrientation.CW) {
                if (triangle.neighborCcw(point) == null) {
                    System.out.println();
                }
                triangle = triangle.neighborCcw(point);
            } else {
                if (triangle.neighborCw(point) == null) {
                    System.out.println();
                }
                triangle = triangle.neighborCw(point);
            }
            DelaunaySweepContext.edgeEvent(tcx, ep, eq, triangle, point);
        } else {
            DelaunaySweepContext.flipEdgeEvent(tcx, ep, eq, triangle, point);
        }
    }

    private static void flipEdgeEvent(DelaunaySweepTriangulator tcx, DelaunayPoint ep, DelaunayPoint eq, DelaunayTriangle triangle, DelaunayPoint point) {
        DelaunayTriangle opposite = triangle.neighborAcross(point);
        DelaunayPoint oppositePoint = opposite.oppositePoint(triangle, point);
        if (opposite == null) {
            throw new RuntimeException("[BUG:FIXME] FLIP failed due to missing triangle");
        }
        if (triangle.getConstrainedEdgeAcross(point)) {
            throw new RuntimeException("Intersecting Constraints");
        }
        if (tcx.isDebugEnabled()) {
            ((DelaunaySweepDebugContext)tcx.getDebugContext()).setPrimaryTriangle();
            ((DelaunaySweepDebugContext)tcx.getDebugContext()).setSecondaryTriangle();
        }
        boolean inScanArea = TriangulationUtil.inScanArea(point, triangle.pointCcw(point), triangle.pointCw(point), oppositePoint);
        if (inScanArea) {
            DelaunaySweepContext.rotateTrianglePair(triangle, point, opposite, oppositePoint);
            tcx.mapTriangleToNodes(triangle);
            tcx.mapTriangleToNodes(opposite);
            if (point == eq && oppositePoint == ep) {
                if (eq == tcx.edgeEvent.constrainedEdge.endPoint && ep == tcx.edgeEvent.constrainedEdge.startPoint) {
                    if (tcx.isDebugEnabled()) {
                        System.out.println("[FLIP] - constrained edge done");
                    }
                    triangle.markConstrainedEdge(ep, eq);
                    opposite.markConstrainedEdge(ep, eq);
                    DelaunaySweepContext.legalize(tcx, triangle);
                    DelaunaySweepContext.legalize(tcx, opposite);
                } else if (tcx.isDebugEnabled()) {
                    System.out.println("[FLIP] - subedge done");
                }
            } else {
                if (tcx.isDebugEnabled()) {
                    System.out.println("[FLIP] - flipping and continuing with triangle still crossing edge");
                }
                TriangleOrientation orientation = TriangulationUtil.orient2d(eq, oppositePoint, ep);
                triangle = DelaunaySweepContext.nextFlipTriangle(tcx, orientation, triangle, opposite, point, oppositePoint);
                DelaunaySweepContext.flipEdgeEvent(tcx, ep, eq, triangle, point);
            }
        } else {
            oppositePoint = DelaunaySweepContext.nextFlipPoint(ep, eq, opposite, oppositePoint);
            DelaunaySweepContext.flipScanEdgeEvent(tcx, ep, eq, triangle, opposite, oppositePoint);
            DelaunaySweepContext.edgeEvent(tcx, ep, eq, triangle, point);
        }
    }

    private static DelaunayPoint nextFlipPoint(DelaunayPoint ep, DelaunayPoint eq, DelaunayTriangle opposite, DelaunayPoint oppositePoint) {
        TriangleOrientation triangleOrientation = TriangulationUtil.orient2d(eq, oppositePoint, ep);
        if (triangleOrientation == TriangleOrientation.CW) {
            return opposite.pointCcw(oppositePoint);
        }
        if (triangleOrientation == TriangleOrientation.CCW) {
            return opposite.pointCw(oppositePoint);
        }
        throw new DelaunaySweepContextRuntimeException("Point on constrained edge not supported yet");
    }

    private static DelaunayTriangle nextFlipTriangle(DelaunaySweepTriangulator tcx, TriangleOrientation orientation, DelaunayTriangle triangle, DelaunayTriangle opposite, DelaunayPoint point, DelaunayPoint oppositePoint) {
        if (orientation == TriangleOrientation.CCW) {
            int oppositeEdgeIndex = opposite.edgeIndex(point, oppositePoint);
            opposite.delaunayEdges[oppositeEdgeIndex] = true;
            DelaunaySweepContext.legalize(tcx, opposite);
            opposite.clearDelaunayEdges();
            return triangle;
        }
        int edgeIndex = triangle.edgeIndex(point, oppositePoint);
        triangle.delaunayEdges[edgeIndex] = true;
        DelaunaySweepContext.legalize(tcx, triangle);
        triangle.clearDelaunayEdges();
        return opposite;
    }

    private static void flipScanEdgeEvent(DelaunaySweepTriangulator tcx, DelaunayPoint ep, DelaunayPoint eq, DelaunayTriangle flipTriangle, DelaunayTriangle triangle, DelaunayPoint point) {
        DelaunayPoint scanPoint = point;
        DelaunayTriangle scanTriangle = triangle;
        DelaunayTriangle opposite;
        DelaunayPoint oppositePoint;
        while (true) {
            opposite = scanTriangle.neighborAcross(scanPoint);
            oppositePoint = opposite.oppositePoint(scanTriangle, scanPoint);
            if (opposite == null) {
                throw new RuntimeException("[BUG:FIXME] FLIP failed due to missing triangle");
            }
            if (tcx.isDebugEnabled()) {
                System.out.println("[FLIP:SCAN] - scan next point");
                ((DelaunaySweepDebugContext)tcx.getDebugContext()).setPrimaryTriangle();
                ((DelaunaySweepDebugContext)tcx.getDebugContext()).setSecondaryTriangle();
            }
            boolean inScanArea = TriangulationUtil.inScanArea(eq, flipTriangle.pointCcw(eq), flipTriangle.pointCw(eq), oppositePoint);
            if (inScanArea) break;
            scanPoint = DelaunaySweepContext.nextFlipPoint(ep, eq, opposite, oppositePoint);
            scanTriangle = opposite;
        }
        DelaunaySweepContext.flipEdgeEvent(tcx, eq, oppositePoint, opposite, oppositePoint);
    }

    private static boolean isLargeHole(DelaunayAdvancingFrontNode node) {
        double angle = DelaunaySweepContext.computeAngle(node.point, node.next.point, node.prev.point);
        return angle > 1.5707963267948966 || angle < 0.0;
    }

    private static void fillBasinRecursive(DelaunaySweepTriangulator tcx, DelaunayAdvancingFrontNode node) {
        while (!DelaunaySweepContext.isShallow(tcx, node)) {
            DelaunaySweepContext.fill(tcx, node);
            if (node.prev == tcx.basin.leftNode && node.next == tcx.basin.rightNode) {
                return;
            }
            TriangleOrientation orientation;
            if (node.prev == tcx.basin.leftNode) {
                orientation = TriangulationUtil.orient2d(node.point, node.next.point, node.next.next.point);
                if (orientation == TriangleOrientation.CW) {
                    return;
                }
                node = node.next;
                continue;
            }
            if (node.next == tcx.basin.rightNode) {
                orientation = TriangulationUtil.orient2d(node.point, node.prev.point, node.prev.prev.point);
                if (orientation == TriangleOrientation.CCW) {
                    return;
                }
                node = node.prev;
                continue;
            }
            node = node.prev.point.getY() < node.next.point.getY() ? node.prev : node.next;
        }
    }

    private static boolean isShallow(DelaunaySweepTriangulator tcx, DelaunayAdvancingFrontNode node) {
        double height = tcx.basin.isLeftHighest ? tcx.basin.leftNode.getPoint().getY() - node.getPoint().getY() : tcx.basin.rightNode.getPoint().getY() - node.getPoint().getY();
        return tcx.basin.width > height;
    }

    private static double computeAngle(DelaunayPoint origin, DelaunayPoint pa, DelaunayPoint pb) {
        double px = origin.getX();
        double py = origin.getY();
        double ax = pa.getX() - px;
        double ay = pa.getY() - py;
        double bx = pb.getX() - px;
        double by = pb.getY() - py;
        return Math.atan2(ax * by - ay * bx, ax * bx + ay * by);
    }

    private static void fill(DelaunaySweepTriangulator tcx, DelaunayAdvancingFrontNode node) {
        DelaunayTriangle triangle = new DelaunayTriangle(node.prev.point, node.point, node.next.point);
        triangle.markNeighbor(node.prev.triangle);
        triangle.markNeighbor(node.triangle);
        tcx.addToList(triangle);
        node.prev.next = node.next;
        node.next.prev = node.prev;
        if (!DelaunaySweepContext.legalize(tcx, triangle)) {
            tcx.mapTriangleToNodes(triangle);
        }
    }

    private static boolean legalize(DelaunaySweepTriangulator tcx, DelaunayTriangle triangle) {
        int i = 0;
        while (i < 3) {
            DelaunayTriangle opposite;
            if (!triangle.delaunayEdges[i] && (opposite = triangle.neighbors[i]) != null) {
                DelaunayPoint point = triangle.points[i];
                DelaunayPoint oppositePoint = opposite.oppositePoint(triangle, point);
                int oppositeIndex = opposite.indexOf(oppositePoint);
                if (opposite.constrainedEdges[oppositeIndex] || opposite.delaunayEdges[oppositeIndex]) {
                    triangle.constrainedEdges[i] = opposite.constrainedEdges[oppositeIndex];
                } else {
                    boolean inside = TriangulationUtil.smartIncircle(point, triangle.pointCcw(point), triangle.pointCw(point), oppositePoint);
                    if (inside) {
                        triangle.delaunayEdges[i] = true;
                        opposite.delaunayEdges[oppositeIndex] = true;
                        DelaunaySweepContext.rotateTrianglePair(triangle, point, opposite, oppositePoint);
                        inside = !DelaunaySweepContext.legalize(tcx, triangle);
                        if (inside) {
                            tcx.mapTriangleToNodes(triangle);
                        }
                        inside = !DelaunaySweepContext.legalize(tcx, opposite);
                        if (inside) {
                            tcx.mapTriangleToNodes(opposite);
                        }
                        triangle.delaunayEdges[i] = false;
                        opposite.delaunayEdges[oppositeIndex] = false;
                        return true;
                    }
                }
            }
            ++i;
        }
        return false;
    }

    private static void rotateTrianglePair(DelaunayTriangle triangle, DelaunayPoint point, DelaunayTriangle opposite, DelaunayPoint oppositePoint) {
        DelaunayTriangle neighborCcw = triangle.neighborCcw(point);
        DelaunayTriangle neighborCw = triangle.neighborCw(point);
        DelaunayTriangle oppNeighborCcw = opposite.neighborCcw(oppositePoint);
        DelaunayTriangle oppNeighborCw = opposite.neighborCw(oppositePoint);
        boolean constrainedCcw = triangle.getConstrainedEdgeCcw(point);
        boolean constrainedCw = triangle.getConstrainedEdgeCw(point);
        boolean oppConstrainedCcw = opposite.getConstrainedEdgeCcw(oppositePoint);
        boolean oppConstrainedCw = opposite.getConstrainedEdgeCw(oppositePoint);
        boolean delaunayCcw = triangle.getDelaunayEdgeCcw(point);
        boolean delaunayCw = triangle.getDelaunayEdgeCw(point);
        boolean oppDelaunayCcw = opposite.getDelaunayEdgeCcw(oppositePoint);
        boolean oppDelaunayCw = opposite.getDelaunayEdgeCw(oppositePoint);
        triangle.legalize(point, oppositePoint);
        opposite.legalize(oppositePoint, point);
        opposite.setDelaunayEdgeCcw(point, delaunayCcw);
        triangle.setDelaunayEdgeCw(point, delaunayCw);
        triangle.setDelaunayEdgeCcw(oppositePoint, oppDelaunayCcw);
        opposite.setDelaunayEdgeCw(oppositePoint, oppDelaunayCw);
        opposite.setConstrainedEdgeCcw(point, constrainedCcw);
        triangle.setConstrainedEdgeCw(point, constrainedCw);
        triangle.setConstrainedEdgeCcw(oppositePoint, oppConstrainedCcw);
        opposite.setConstrainedEdgeCw(oppositePoint, oppConstrainedCw);
        triangle.clearNeighbors();
        opposite.clearNeighbors();
        if (neighborCcw != null) {
            opposite.markNeighbor(neighborCcw);
        }
        if (neighborCw != null) {
            triangle.markNeighbor(neighborCw);
        }
        if (oppNeighborCcw != null) {
            triangle.markNeighbor(oppNeighborCcw);
        }
        if (oppNeighborCw != null) {
            opposite.markNeighbor(oppNeighborCw);
        }
        triangle.markNeighbor(opposite);
    }

    public static final class DelaunaySweepContextRuntimeException extends RuntimeException {
        public DelaunaySweepContextRuntimeException(String message) {
            super(message);
        }
    }
}
