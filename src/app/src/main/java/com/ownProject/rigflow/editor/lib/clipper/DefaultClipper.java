package com.ownProject.rigflow.editor.lib.clipper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public final class DefaultClipper extends ClipperBase {
    private int clipType;
    private ClipperScanbeam maximaList = null;
    private ClipperEdge sortedEdges = null;
    private final ArrayList<ClipperIntersectNode> intersectList = new ArrayList<>();
    private final Comparator intersectNodeComparator = new Comparator() {
        public int compare(Object first, Object second) {
            ClipperIntersectNode secondNode = (ClipperIntersectNode)second;
            ClipperIntersectNode clipperIntersectNode = (ClipperIntersectNode)first;
            long diff = secondNode.point.y - clipperIntersectNode.point.y;
            return diff > 0L ? 1 : (diff < 0L ? -1 : 0);
        }
    };
    private int clipFillType;
    private int subjFillType;
    private final ArrayList<ClipperJoin> joins = new ArrayList<>();
    private final ArrayList<ClipperJoin> ghostJoins = new ArrayList<>();
    private boolean usingPolyTree = false;
    private ClipperZFillCallback zFillFunction;
    private final boolean reverseSolution;
    private final boolean strictlySimple;

    private static void getHorzDirection(ClipperEdge horzEdge, int[] dir, long[] left, long[] right) {
        if (horzEdge.bot.x < horzEdge.top.x) {
            left[0] = horzEdge.bot.x;
            right[0] = horzEdge.top.x;
            dir[0] = ClipperDirection.LEFT_TO_RIGHT;
        } else {
            left[0] = horzEdge.top.x;
            right[0] = horzEdge.bot.x;
            dir[0] = ClipperDirection.RIGHT_TO_LEFT;
        }
    }

    private static boolean hasFirstLeftAncestor(ClipperOutRec outRec, ClipperOutRec ancestor) {
        do {
            outRec = outRec.firstLeft;
            if (outRec != ancestor) continue;
            return true;
        } while (outRec != null);
        return false;
    }

    private static boolean isPolyInside(ClipperOutPt innerPts, ClipperOutPt outerPts) {
        ClipperOutPt op = innerPts;
        do {
            int pipResult = DefaultClipper.pointInPolygon(op, outerPts);
            if (pipResult < 0) continue;
            return pipResult > 0;
        } while ((op = op.next) != innerPts);
        return true;
    }

    private static int pointInPolygon(ClipperOutPt op, ClipperOutPt outerPts) {
        ClipperOutPt polyOp = outerPts;
        LongPoint longPoint = op.pt;
        int result = 0;
        ClipperOutPt startOp = polyOp;
        long ptX = longPoint.x;
        long ptY = longPoint.y;
        ClipperOutPt clipperOutPt = polyOp;
        long poly0X = clipperOutPt.pt.x;
        ClipperOutPt clipperOutPt2 = polyOp;
        long poly0Y = clipperOutPt2.pt.y;
        do {
            polyOp = polyOp.next;
            long poly1X = polyOp.pt.x;
            ClipperOutPt clipperOutPt3 = polyOp;
            long poly1Y = clipperOutPt3.pt.y;
            if (poly1Y == ptY && (poly1X == ptX || poly0Y == ptY && poly1X > ptX == poly0X < ptX)) {
                return -1;
            }
            if (poly0Y < ptY != poly1Y < ptY) {
                double cross;
                if (poly0X >= ptX) {
                    if (poly1X > ptX) {
                        result = 1 - result;
                    } else {
                        cross = (double)(poly0X - ptX) * (double)(poly1Y - ptY) - (double)(poly1X - ptX) * (double)(poly0Y - ptY);
                        if (cross == 0.0) {
                            return -1;
                        }
                        if (cross > 0.0 == poly1Y > poly0Y) {
                            result = 1 - result;
                        }
                    }
                } else if (poly1X > ptX) {
                    cross = (double)(poly0X - ptX) * (double)(poly1Y - ptY) - (double)(poly1X - ptX) * (double)(poly0Y - ptY);
                    if (cross == 0.0) {
                        return -1;
                    }
                    if (cross > 0.0 == poly1Y > poly0Y) {
                        result = 1 - result;
                    }
                }
            }
            poly0X = poly1X;
            poly0Y = poly1Y;
        } while (startOp != polyOp);
        return result;
    }

    public DefaultClipper() {
        this(0);
    }

    public DefaultClipper(int initOptions) {
        super((4 & initOptions) != 0);
        this.scanbeam = null;
        this.activeEdges = null;
        this.reverseSolution = (1 & initOptions) != 0;
        this.strictlySimple = (2 & initOptions) != 0;
        this.zFillFunction = null;
    }

    private void addEdgeToSEL(ClipperEdge edge) {
        if (this.sortedEdges == null) {
            this.sortedEdges = edge;
            edge.prevInSEL = null;
            edge.nextInSEL = null;
        } else {
            edge.nextInSEL = this.sortedEdges;
            edge.prevInSEL = null;
            this.sortedEdges.prevInSEL = edge;
            this.sortedEdges = edge;
        }
    }

    private void addJoin(ClipperOutPt firstOp, ClipperOutPt secondOp, LongPoint offPt) {
        ClipperJoin join = new ClipperJoin();
        join.firstOutPt = firstOp;
        join.secondOutPt = secondOp;
        LongPoint offPtCopy = new LongPoint(offPt);
        join.offPt = offPtCopy;
        this.joins.add(join);
    }

    private void addLocalMaxPoly(ClipperEdge e1, ClipperEdge e2, LongPoint pt) {
        this.addOutPt(e1, pt);
        if (e2.windDelta == 0) {
            this.addOutPt(e2, pt);
        }
        if (e1.outIdx == e2.outIdx) {
            e1.outIdx = -1;
            e2.outIdx = -1;
        } else if (e1.outIdx < e2.outIdx) {
            this.appendPolygon(e1, e2);
        } else {
            this.appendPolygon(e2, e1);
        }
    }

    private ClipperOutPt addLocalMinPoly(ClipperEdge e1, ClipperEdge e2, LongPoint pt) {
        ClipperEdge edge;
        ClipperOutPt result;
        ClipperEdge prevEdge;
        if (e2.isHorizontal() || e1.dx > e2.dx) {
            result = this.addOutPt(e1, pt);
            e2.outIdx = e1.outIdx;
            e1.side = ClipperEdgeSide.LEFT;
            e2.side = ClipperEdgeSide.RIGHT;
            edge = e1;
            prevEdge = edge.prevInAEL == e2 ? e2.prevInAEL : edge.prevInAEL;
        } else {
            result = this.addOutPt(e2, pt);
            e1.outIdx = e2.outIdx;
            e1.side = ClipperEdgeSide.RIGHT;
            e2.side = ClipperEdgeSide.LEFT;
            edge = e2;
            prevEdge = edge.prevInAEL == e1 ? e1.prevInAEL : edge.prevInAEL;
        }
        if (prevEdge != null && prevEdge.outIdx >= 0 && prevEdge.top.y < pt.y && edge.top.y < pt.y) {
            long prevX = ClipperEdge.topX(prevEdge, pt.y);
            long edgeX = ClipperEdge.topX(edge, pt.y);
            if (prevX == edgeX && edge.windDelta != 0 && prevEdge.windDelta != 0 && ClipperPoint.slopesEqualSegments(new LongPoint(prevX, pt.y), prevEdge.top, new LongPoint(edgeX, pt.y), edge.top)) {
                ClipperOutPt clipperOutPt = this.addOutPt(prevEdge, pt);
                this.addJoin(result, clipperOutPt, edge.top);
            }
        }
        return result;
    }

    private ClipperOutPt addOutPt(ClipperEdge edge, LongPoint pt) {
        if (edge.outIdx < 0) {
            ClipperOutRec outRec = this.createOutRec();
            outRec.isOpen = edge.windDelta == 0;
            ClipperOutPt newOp = new ClipperOutPt();
            outRec.points = newOp;
            newOp.idx = outRec.index;
            newOp.pt = new LongPoint(pt);
            newOp.next = newOp;
            newOp.prev = newOp;
            if (!outRec.isOpen) {
                this.setHoleState(edge, outRec);
            }
            edge.outIdx = outRec.index;
            return newOp;
        }
        ClipperOutRec existingRec = this.polyOuts.get(edge.outIdx);
        ClipperOutPt firstOp = existingRec.points;
        boolean toFront = edge.side == ClipperEdgeSide.LEFT;
        if (toFront) {
            if (pt.equals(firstOp.pt)) {
                return firstOp;
            }
        }
        if (!toFront) {
            if (pt.equals(firstOp.prev.pt)) {
                return firstOp.prev;
            }
        }
        ClipperOutPt insertedOp = new ClipperOutPt();
        insertedOp.idx = existingRec.index;
        insertedOp.pt = new LongPoint(pt);
        insertedOp.next = firstOp;
        insertedOp.prev = firstOp.prev;
        insertedOp.prev.next = insertedOp;
        firstOp.prev = insertedOp;
        if (toFront) {
            existingRec.points = insertedOp;
        }
        return insertedOp;
    }

    private void appendPolygon(ClipperEdge e1, ClipperEdge e2) {
        ClipperOutRec firstRec = this.polyOuts.get(e1.outIdx);
        ClipperOutRec secondRec = this.polyOuts.get(e2.outIdx);
        ClipperOutRec holeStateRec = DefaultClipper.hasFirstLeftAncestor(firstRec, secondRec) ? secondRec : (DefaultClipper.hasFirstLeftAncestor(secondRec, firstRec) ? firstRec : ClipperOutPt.getLowermostRec(firstRec, secondRec));
        ClipperOutPt firstLeft = firstRec.points;
        ClipperOutPt firstRight = firstLeft.prev;
        ClipperOutRec secondLeft = secondRec;
        ClipperOutPt points = secondLeft.points;
        ClipperOutPt secondRight = points.prev;
        if (e1.side == ClipperEdgeSide.LEFT) {
            if (e2.side == ClipperEdgeSide.LEFT) {
                points.reversePolyPtLinks();
                points.next = firstLeft;
                firstLeft.prev = points;
                firstRight.next = secondRight;
                secondRight.prev = firstRight;
                firstRec.points = secondRight;
            } else {
                secondRight.next = firstLeft;
                firstLeft.prev = secondRight;
                points.prev = firstRight;
                firstRight.next = points;
                firstRec.points = points;
            }
        } else if (e2.side == ClipperEdgeSide.RIGHT) {
            points.reversePolyPtLinks();
            firstRight.next = secondRight;
            secondRight.prev = firstRight;
            points.next = firstLeft;
            firstLeft.prev = points;
        } else {
            firstRight.next = points;
            points.prev = firstRight;
            firstLeft.prev = secondRight;
            secondRight.next = firstLeft;
        }
        firstRec.bottomPoint = null;
        if (holeStateRec.equals(secondRec)) {
            if (secondRec.firstLeft != firstRec) {
                firstRec.firstLeft = secondRec.firstLeft;
            }
            firstRec.isHole = secondRec.isHole;
        }
        secondRec.points = null;
        secondRec.bottomPoint = null;
        secondRec.firstLeft = firstRec;
        int okIdx = e1.outIdx;
        int obsoleteIdx = e2.outIdx;
        e1.outIdx = -1;
        e2.outIdx = -1;
        ClipperEdge edge = this.activeEdges;
        while (edge != null) {
            if (edge.outIdx == obsoleteIdx) {
                edge.outIdx = okIdx;
                edge.side = e1.side;
                break;
            }
            edge = edge.nextInAEL;
        }
        secondRec.index = firstRec.index;
    }

    private void buildResult(ClipperPaths clipperPaths) {
        clipperPaths.clear();
        for (int j = 0; j < this.polyOuts.size(); ++j) {
            int pointCount = 0;
            ClipperOutRec outRec = this.polyOuts.get(j);
            if (outRec.points == null) continue;
            ClipperOutPt op = outRec.points.prev;
            ClipperOutPt startOp = op;
            int countResult;
            if (op == null) {
                countResult = 0;
            } else {
                int counter = 0;
                ClipperOutPt countOp = startOp;
                do {
                    ++counter;
                } while ((countOp = countOp.next) != startOp);
                countResult = pointCount = counter;
            }
            if (countResult < 2) continue;
            ClipperPath clipperPath = new ClipperPath(pointCount);
            for (int k = 0; k < pointCount; ++k) {
                clipperPath.add(new LongPoint(op.pt));
                op = op.prev;
            }
            clipperPaths.add(clipperPath);
        }
    }

    private boolean popEdgeFromSEL(ClipperEdge[] edgeHolder) {
        edgeHolder[0] = this.sortedEdges;
        if (edgeHolder[0] == null) {
            return false;
        }
        ClipperEdge edge = edgeHolder[0];
        this.sortedEdges = edgeHolder[0].nextInSEL;
        if (this.sortedEdges != null) {
            this.sortedEdges.prevInSEL = null;
        }
        edge.nextInSEL = null;
        edge.prevInSEL = null;
        return true;
    }

    private boolean horzSegmentsOverlap(long seg1a, long seg1b, long seg2a, long seg2b) {
        long swap;
        if (seg1a > seg1b) {
            swap = seg1a;
            seg1a = seg1b;
            seg1b = swap;
        }
        if (seg2a > seg2b) {
            swap = seg2a;
            seg2a = seg2b;
            seg2b = swap;
        }
        return seg1a < seg2b && seg2a < seg1b;
    }

    private void doSimplePolygons() {
        int outRecIndex = 0;
        while (outRecIndex < this.polyOuts.size()) {
            ClipperOutRec outRec = this.polyOuts.get(outRecIndex++);
            ClipperOutPt op = outRec.points;
            if (op == null || outRec.isOpen) continue;
            do {
                ClipperOutPt otherOp = op.next;
                while (otherOp != outRec.points) {
                    if (op.pt.equals(otherOp.pt) && !otherOp.next.equals(op) && !otherOp.prev.equals(op)) {
                        ClipperOutPt opPrev = op.prev;
                        ClipperOutPt otherOpPrev = otherOp.prev;
                        op.prev = otherOpPrev;
                        otherOpPrev.next = op;
                        otherOp.prev = opPrev;
                        opPrev.next = otherOp;
                        outRec.points = op;
                        ClipperOutRec newOutRec = this.createOutRec();
                        newOutRec.points = otherOp;
                        this.updateOutPtIdxs(newOutRec);
                        if (DefaultClipper.isPolyInside(newOutRec.points, outRec.points)) {
                            newOutRec.isHole = !outRec.isHole;
                            newOutRec.firstLeft = outRec;
                            if (this.usingPolyTree) {
                                this.fixupFirstLeftsSplit(newOutRec, outRec);
                            }
                        } else if (DefaultClipper.isPolyInside(outRec.points, newOutRec.points)) {
                            newOutRec.isHole = outRec.isHole;
                            outRec.isHole = !newOutRec.isHole;
                            newOutRec.firstLeft = outRec.firstLeft;
                            outRec.firstLeft = newOutRec;
                            if (this.usingPolyTree) {
                                this.fixupFirstLeftsSplit(outRec, newOutRec);
                            }
                        } else {
                            newOutRec.isHole = outRec.isHole;
                            newOutRec.firstLeft = outRec.firstLeft;
                            if (this.usingPolyTree) {
                                this.fixupFirstLeftsContained(outRec, newOutRec);
                            }
                        }
                        otherOp = op;
                    }
                    otherOp = otherOp.next;
                }
                op = op.next;
            } while (op != outRec.points);
        }
    }

    private boolean edgesAdjacent(ClipperIntersectNode node) {
        return node.edge1.nextInSEL == node.edge2 || node.edge1.prevInSEL == node.edge2;
    }

    public boolean execute(int clipOperation, ClipperPaths solution, int subjFill, int clipFill) {
        synchronized (this) {
            if (this.hasOpenPaths) {
                throw new IllegalStateException("Error: PolyTree struct is needed for open path clipping.");
            }
            solution.clear();
            this.subjFillType = subjFill;
            this.clipFillType = clipFill;
            this.clipType = clipOperation;
            this.usingPolyTree = false;
            try {
                boolean succeeded = this.executeInternal();
                if (succeeded) {
                    this.buildResult(solution);
                }
                return succeeded;
            }
            finally {
                this.polyOuts.clear();
            }
        }
    }

    private boolean executeInternal() {
        try {
            this.reset();
            this.sortedEdges = null;
            this.maximaList = null;
            long[] botYHolder = new long[1];
            long[] topYHolder = new long[1];
            if (!this.popScanbeam(botYHolder)) {
                boolean emptyResult = false;
                return emptyResult;
            }
            this.insertLocalMinimaIntoAEL(botYHolder[0]);
            while (this.popScanbeam(topYHolder) || this.localMinimaPending()) {
                this.processHorizontals();
                this.ghostJoins.clear();
                if (!this.processIntersections(topYHolder[0])) {
                    boolean intersectResult = false;
                    return intersectResult;
                }
                long topY = topYHolder[0];
                ClipperEdge edge = this.activeEdges;
                while (edge != null) {
                    double topYAsDouble = topY;
                    ClipperEdge activeEdge = edge;
                    boolean isMaximaEdge = activeEdge.top.y == topYAsDouble && activeEdge.nextInLML == null;
                    if (isMaximaEdge) {
                        ClipperEdge prevEdge = edge.getMaximaPairEx();
                        isMaximaEdge = prevEdge == null || !prevEdge.isHorizontal();
                    }
                    if (isMaximaEdge) {
                        if (this.strictlySimple) {
                            long topX = edge.top.x;
                            ClipperScanbeam newMaxima = new ClipperScanbeam(this);
                            newMaxima.x = topX;
                            if (this.maximaList == null) {
                                this.maximaList = newMaxima;
                                this.maximaList.next = null;
                                this.maximaList.prev = null;
                            } else if (topX < this.maximaList.x) {
                                newMaxima.next = this.maximaList;
                                newMaxima.prev = null;
                                this.maximaList = newMaxima;
                            } else {
                                ClipperScanbeam maximaCursor = this.maximaList;
                                while (maximaCursor.next != null && topX >= maximaCursor.next.x) {
                                    maximaCursor = maximaCursor.next;
                                }
                                if (topX != maximaCursor.x) {
                                    newMaxima.next = maximaCursor.next;
                                    newMaxima.prev = maximaCursor;
                                    if (maximaCursor.next != null) {
                                        maximaCursor.next.prev = newMaxima;
                                    }
                                    maximaCursor.next = newMaxima;
                                }
                            }
                        }
                        ClipperEdge prevInAEL = edge.prevInAEL;
                        ClipperEdge maximaEdge = edge;
                        ClipperEdge maxPair = maximaEdge.getMaximaPairEx();
                        if (maxPair == null) {
                            if (maximaEdge.outIdx >= 0) {
                                this.addOutPt(maximaEdge, maximaEdge.top);
                            }
                            this.deleteFromAEL(maximaEdge);
                        } else {
                            ClipperEdge clipperEdge = maximaEdge.nextInAEL;
                            while (clipperEdge != null && clipperEdge != maxPair) {
                                LongPoint longPoint = new LongPoint(maximaEdge.top);
                                this.intersectEdges(maximaEdge, clipperEdge, longPoint);
                                maximaEdge.setTop(new LongPoint(longPoint));
                                this.swapPositionsInAEL(maximaEdge, clipperEdge);
                                clipperEdge = maximaEdge.nextInAEL;
                            }
                            if (maximaEdge.outIdx == -1 && maxPair.outIdx == -1) {
                                this.deleteFromAEL(maximaEdge);
                                this.deleteFromAEL(maxPair);
                            } else if (maximaEdge.outIdx >= 0 && maxPair.outIdx >= 0) {
                                if (maximaEdge.outIdx >= 0) {
                                    this.addLocalMaxPoly(maximaEdge, maxPair, maximaEdge.top);
                                }
                                this.deleteFromAEL(maximaEdge);
                                this.deleteFromAEL(maxPair);
                            } else if (maximaEdge.windDelta == 0) {
                                if (maximaEdge.outIdx >= 0) {
                                    this.addOutPt(maximaEdge, maximaEdge.top);
                                    maximaEdge.outIdx = -1;
                                }
                                this.deleteFromAEL(maximaEdge);
                                if (maxPair.outIdx >= 0) {
                                    this.addOutPt(maxPair, maximaEdge.top);
                                    maxPair.outIdx = -1;
                                }
                                this.deleteFromAEL(maxPair);
                            } else {
                                throw new IllegalStateException("DoMaxima error");
                            }
                        }
                        if (prevInAEL == null) {
                            edge = this.activeEdges;
                            continue;
                        }
                        edge = prevInAEL.nextInAEL;
                        continue;
                    }
                    if (edge.isIntermediate(topY) && edge.nextInLML.isHorizontal()) {
                        ClipperEdge[] clipperEdgeArray = new ClipperEdge[]{edge};
                        this.updateEdgeIntoAEL(clipperEdgeArray);
                        edge = clipperEdgeArray[0];
                        if (edge.outIdx >= 0) {
                            this.addOutPt(edge, edge.bot);
                        }
                        this.addEdgeToSEL(edge);
                    } else {
                        edge.curr.x = ClipperEdge.topX(edge, topY);
                        edge.curr.y = topY;
                        if (edge.top.y == topY) {
                            edge.curr.z = edge.top.z;
                        } else if (edge.bot.y == topY) {
                            edge.curr.z = edge.bot.z;
                        } else {
                            edge.curr.z = 0L;
                        }
                    }
                    if (this.strictlySimple) {
                        ClipperEdge prevInAEL = edge.prevInAEL;
                        if (edge.outIdx >= 0 && edge.windDelta != 0 && prevInAEL != null && prevInAEL.outIdx >= 0 && prevInAEL.curr.x == edge.curr.x && prevInAEL.windDelta != 0) {
                            LongPoint longPoint = new LongPoint(edge.curr);
                            this.setZ(longPoint, prevInAEL, edge);
                            ClipperOutPt clipperOutPt2 = this.addOutPt(prevInAEL, longPoint);
                            ClipperOutPt clipperOutPt = this.addOutPt(edge, longPoint);
                            this.addJoin(clipperOutPt2, clipperOutPt, longPoint);
                        }
                    }
                    edge = edge.nextInAEL;
                }
                this.processHorizontals();
                this.maximaList = null;
                edge = this.activeEdges;
                while (edge != null) {
                    if (edge.isIntermediate(topY)) {
                        ClipperOutPt op = null;
                        if (edge.outIdx >= 0) {
                            ClipperEdge intermediateEdge = edge;
                            op = this.addOutPt(intermediateEdge, intermediateEdge.top);
                        }
                        ClipperEdge[] clipperEdgeArray = new ClipperEdge[]{edge};
                        this.updateEdgeIntoAEL(clipperEdgeArray);
                        edge = clipperEdgeArray[0];
                        ClipperEdge prevInAEL = edge.prevInAEL;
                        ClipperEdge nextInAEL = edge.nextInAEL;
                        if (prevInAEL != null && prevInAEL.curr.x == edge.bot.x && prevInAEL.curr.y == edge.bot.y && op != null && prevInAEL.outIdx >= 0 && prevInAEL.curr.y > prevInAEL.top.y && ClipperPoint.slopesEqualSegments(edge.curr, edge.top, prevInAEL.curr, prevInAEL.top) && edge.windDelta != 0 && prevInAEL.windDelta != 0) {
                            ClipperOutPt clipperOutPt = this.addOutPt(prevInAEL, edge.bot);
                            this.addJoin(op, clipperOutPt, edge.top);
                        } else if (nextInAEL != null && nextInAEL.curr.x == edge.bot.x && nextInAEL.curr.y == edge.bot.y && op != null && nextInAEL.outIdx >= 0 && nextInAEL.curr.y > nextInAEL.top.y && ClipperPoint.slopesEqualSegments(edge.curr, edge.top, nextInAEL.curr, nextInAEL.top) && edge.windDelta != 0 && nextInAEL.windDelta != 0) {
                            ClipperOutPt clipperOutPt = this.addOutPt(nextInAEL, edge.bot);
                            this.addJoin(op, clipperOutPt, edge.top);
                        }
                    }
                    edge = edge.nextInAEL;
                }
                botYHolder[0] = topYHolder[0];
                this.insertLocalMinimaIntoAEL(botYHolder[0]);
            }
            for (ClipperOutRec clipperOutRec : this.polyOuts) {
                if (clipperOutRec.points == null || clipperOutRec.isOpen || (clipperOutRec.isHole ^ this.reverseSolution) != clipperOutRec.area() > 0.0) continue;
                clipperOutRec.points.reversePolyPtLinks();
            }
            this.joinCommonEdges();
            for (ClipperOutRec clipperOutRec : this.polyOuts) {
                if (clipperOutRec.points == null) continue;
                if (clipperOutRec.isOpen) {
                    this.fixupOutPolygon(clipperOutRec);
                    continue;
                }
                this.fixupOutPolygon(clipperOutRec);
            }
            if (this.strictlySimple) {
                this.doSimplePolygons();
            }
            boolean success = true;
            return success;
        }
        finally {
            this.joins.clear();
            this.ghostJoins.clear();
        }
    }

    private void fixupFirstLeftsContained(ClipperOutRec oldOutRec, ClipperOutRec newOutRec) {
        for (ClipperOutRec outRec : this.polyOuts) {
            ClipperOutRec firstLeft = ClipperOutRec.parseFirstLeft(outRec.firstLeft);
            if (outRec.points == null || firstLeft != oldOutRec || !DefaultClipper.isPolyInside(outRec.points, newOutRec.points)) continue;
            outRec.firstLeft = newOutRec;
        }
    }

    private void fixupFirstLeftsSplit(ClipperOutRec innerOutRec, ClipperOutRec outerOutRec) {
        ClipperOutRec outerFirstLeft = outerOutRec.firstLeft;
        for (ClipperOutRec outRec : this.polyOuts) {
            ClipperOutRec firstLeft;
            if (outRec.points == null || outRec == outerOutRec || outRec == innerOutRec || (firstLeft = ClipperOutRec.parseFirstLeft(outRec.firstLeft)) != outerFirstLeft && firstLeft != innerOutRec && firstLeft != outerOutRec) continue;
            if (DefaultClipper.isPolyInside(outRec.points, innerOutRec.points)) {
                outRec.firstLeft = innerOutRec;
                continue;
            }
            if (DefaultClipper.isPolyInside(outRec.points, outerOutRec.points)) {
                outRec.firstLeft = outerOutRec;
                continue;
            }
            if (outRec.firstLeft != innerOutRec && outRec.firstLeft != outerOutRec) continue;
            outRec.firstLeft = outerFirstLeft;
        }
    }

    private void fixupOutPolygon(ClipperOutRec outRec) {
        ClipperOutPt lastOk = null;
        outRec.bottomPoint = null;
        ClipperOutPt currOp = outRec.points;
        boolean keepCollinear = this.preserveCollinear || this.strictlySimple;
        while (true) {
            if (currOp.prev == currOp || currOp.prev == currOp.next) {
                outRec.points = null;
                return;
            }
            if (currOp.pt.equals(currOp.next.pt) || currOp.pt.equals(currOp.prev.pt) || ClipperPoint.slopesEqual(currOp.prev.pt, currOp.pt, currOp.next.pt) && (!keepCollinear || !ClipperPoint.isPt2BetweenPt1AndPt3(currOp.prev.pt, currOp.pt, currOp.next.pt))) {
                lastOk = null;
                currOp.prev.next = currOp.next;
                currOp.next.prev = currOp.prev;
                currOp = currOp.prev;
                continue;
            }
            if (currOp == lastOk) break;
            if (lastOk == null) {
                lastOk = currOp;
            }
            currOp = currOp.next;
        }
        ClipperOutPt newPts = currOp;
        outRec.points = newPts;
    }

    private ClipperOutRec getOutRec(int index) {
        ClipperOutRec outRec = this.polyOuts.get(index);
        while (outRec != this.polyOuts.get(outRec.index)) {
            outRec = this.polyOuts.get(outRec.index);
        }
        return outRec;
    }

    private void insertEdgeIntoAEL(ClipperEdge edge, ClipperEdge startEdge) {
        ClipperEdge insertAfter = startEdge;
        if (this.activeEdges == null) {
            edge.prevInAEL = null;
            edge.nextInAEL = null;
            this.activeEdges = edge;
        } else if (insertAfter == null && ClipperEdge.doesE2InsertBeforeE1(this.activeEdges, edge)) {
            edge.prevInAEL = null;
            edge.nextInAEL = this.activeEdges;
            this.activeEdges.prevInAEL = edge;
            this.activeEdges = edge;
        } else {
            if (insertAfter == null) {
                insertAfter = this.activeEdges;
            }
            while (insertAfter.nextInAEL != null && !ClipperEdge.doesE2InsertBeforeE1(insertAfter.nextInAEL, edge)) {
                insertAfter = insertAfter.nextInAEL;
            }
            edge.nextInAEL = insertAfter.nextInAEL;
            if (insertAfter.nextInAEL != null) {
                insertAfter.nextInAEL.prevInAEL = edge;
            }
            edge.prevInAEL = insertAfter;
            insertAfter.nextInAEL = edge;
        }
    }

    private void insertLocalMinimaIntoAEL(long botY) {
        ClipperLocalMinima[] minimaHolder = new ClipperLocalMinima[1];
        while (this.popLocalMinima(botY, minimaHolder)) {
            ClipperEdge leftBound = minimaHolder[0].leftBound;
            ClipperEdge rightBound = minimaHolder[0].rightBound;
            ClipperOutPt firstOp = null;
            if (leftBound == null) {
                this.insertEdgeIntoAEL(rightBound, null);
                this.setWindingCount(rightBound);
                if (rightBound.isContributing(this.clipFillType, this.subjFillType, this.clipType)) {
                    firstOp = this.addOutPt(rightBound, rightBound.bot);
                }
            } else if (rightBound == null) {
                this.insertEdgeIntoAEL(leftBound, null);
                this.setWindingCount(leftBound);
                if (leftBound.isContributing(this.clipFillType, this.subjFillType, this.clipType)) {
                    firstOp = this.addOutPt(leftBound, leftBound.bot);
                }
                this.insertScanbeam(leftBound.top.y);
            } else {
                this.insertEdgeIntoAEL(leftBound, null);
                this.insertEdgeIntoAEL(rightBound, leftBound);
                this.setWindingCount(leftBound);
                rightBound.windCnt = leftBound.windCnt;
                rightBound.windCnt2 = leftBound.windCnt2;
                if (leftBound.isContributing(this.clipFillType, this.subjFillType, this.clipType)) {
                    firstOp = this.addLocalMinPoly(leftBound, rightBound, leftBound.bot);
                }
                this.insertScanbeam(leftBound.top.y);
            }
            if (rightBound != null) {
                if (rightBound.isHorizontal()) {
                    if (rightBound.nextInLML != null) {
                        this.insertScanbeam(rightBound.nextInLML.top.y);
                    }
                    this.addEdgeToSEL(rightBound);
                } else {
                    this.insertScanbeam(rightBound.top.y);
                }
            }
            if (leftBound == null || rightBound == null) continue;
            if (firstOp != null && rightBound.isHorizontal() && this.ghostJoins.size() > 0 && rightBound.windDelta != 0) {
                for (int j = 0; j < this.ghostJoins.size(); ++j) {
                    ClipperJoin ghostJoin = this.ghostJoins.get(j);
                    if (!this.horzSegmentsOverlap(ghostJoin.firstOutPt.pt.x, ghostJoin.offPt.x, rightBound.bot.x, rightBound.top.x)) continue;
                    this.addJoin(ghostJoin.firstOutPt, firstOp, ghostJoin.offPt);
                }
            }
            if (leftBound.outIdx >= 0 && leftBound.prevInAEL != null && leftBound.prevInAEL.curr.x == leftBound.bot.x && leftBound.prevInAEL.outIdx >= 0 && ClipperPoint.slopesEqualSegments(leftBound.prevInAEL.curr, leftBound.prevInAEL.top, leftBound.curr, leftBound.top) && leftBound.windDelta != 0 && leftBound.prevInAEL.windDelta != 0) {
                ClipperOutPt prevOp = this.addOutPt(leftBound.prevInAEL, leftBound.bot);
                this.addJoin(firstOp, prevOp, leftBound.top);
            }
            if (leftBound.nextInAEL == rightBound) continue;
            if (rightBound.outIdx >= 0 && rightBound.prevInAEL.outIdx >= 0 && ClipperPoint.slopesEqualSegments(rightBound.prevInAEL.curr, rightBound.prevInAEL.top, rightBound.curr, rightBound.top) && rightBound.windDelta != 0 && rightBound.prevInAEL.windDelta != 0) {
                ClipperOutPt rightPrevOp = this.addOutPt(rightBound.prevInAEL, rightBound.bot);
                this.addJoin(firstOp, rightPrevOp, rightBound.top);
            }
            ClipperEdge nextEdge = leftBound.nextInAEL;
            if (nextEdge == null) continue;
            while (nextEdge != rightBound) {
                this.intersectEdges(rightBound, nextEdge, leftBound.curr);
                nextEdge = nextEdge.nextInAEL;
            }
        }
    }

    private void intersectEdges(ClipperEdge e1, ClipperEdge e2, LongPoint pt) {
        boolean e1Contributing = e1.outIdx >= 0;
        boolean e2Contributing = e2.outIdx >= 0;
        this.setZ(pt, e1, e2);
        if (e1.windDelta == 0 || e2.windDelta == 0) {
            if (e1.windDelta == 0 && e2.windDelta == 0) {
                return;
            }
            if (e1.polyType == e2.polyType && e1.windDelta != e2.windDelta && this.clipType == ClipperJoinType.UNION) {
                if (e1.windDelta == 0) {
                    if (e2Contributing) {
                        this.addOutPt(e1, pt);
                        if (e1Contributing) {
                            e1.outIdx = -1;
                        }
                    }
                } else if (e1Contributing) {
                    this.addOutPt(e2, pt);
                    if (e2Contributing) {
                        e2.outIdx = -1;
                    }
                }
            } else if (e1.polyType != e2.polyType) {
                if (e1.windDelta == 0 && Math.abs(e2.windCnt) == 1 && (this.clipType != ClipperJoinType.UNION || e2.windCnt2 == 0)) {
                    this.addOutPt(e1, pt);
                    if (e1Contributing) {
                        e1.outIdx = -1;
                    }
                } else if (e2.windDelta == 0 && Math.abs(e1.windCnt) == 1 && (this.clipType != ClipperJoinType.UNION || e1.windCnt2 == 0)) {
                    this.addOutPt(e2, pt);
                    if (e2Contributing) {
                        e2.outIdx = -1;
                    }
                }
            }
            return;
        }
        if (e1.polyType == e2.polyType) {
            if (e1.isEvenOddAltFillType(this.clipFillType, this.subjFillType)) {
                int oldE1WindCnt = e1.windCnt;
                e1.windCnt = e2.windCnt;
                e2.windCnt = oldE1WindCnt;
            } else {
                e1.windCnt = e1.windCnt + e2.windDelta == 0 ? -e1.windCnt : (e1.windCnt += e2.windDelta);
                e2.windCnt = e2.windCnt - e1.windDelta == 0 ? -e2.windCnt : (e2.windCnt -= e1.windDelta);
            }
        } else {
            if (!e2.isEvenOddAltFillType(this.clipFillType, this.subjFillType)) {
                e1.windCnt2 += e2.windDelta;
            } else {
                e1.windCnt2 = e1.windCnt2 == 0 ? 1 : 0;
            }
            if (!e1.isEvenOddAltFillType(this.clipFillType, this.subjFillType)) {
                e2.windCnt2 -= e1.windDelta;
            } else {
                e2.windCnt2 = e2.windCnt2 == 0 ? 1 : 0;
            }
        }
        int e1FillType2;
        int e1FillType;
        if (e1.polyType == ClipperPolyType.SUBJECT) {
            e1FillType = this.subjFillType;
            e1FillType2 = this.clipFillType;
        } else {
            e1FillType = this.clipFillType;
            e1FillType2 = this.subjFillType;
        }
        int e2FillType2;
        int e2FillType;
        if (e2.polyType == ClipperPolyType.SUBJECT) {
            e2FillType = this.subjFillType;
            e2FillType2 = this.clipFillType;
        } else {
            e2FillType = this.clipFillType;
            e2FillType2 = this.subjFillType;
        }
        int e1Wc;
        switch (e1FillType) {
            case ClipperPolyFillType.POSITIVE:
                e1Wc = e1.windCnt;
                break;
            case ClipperPolyFillType.NEGATIVE:
                e1Wc = -e1.windCnt;
                break;
            default:
                e1Wc = Math.abs(e1.windCnt);
        }
        int e2Wc;
        switch (e2FillType) {
            case ClipperPolyFillType.POSITIVE:
                e2Wc = e2.windCnt;
                break;
            case ClipperPolyFillType.NEGATIVE:
                e2Wc = -e2.windCnt;
                break;
            default:
                e2Wc = Math.abs(e2.windCnt);
        }
        if (e1Contributing && e2Contributing) {
            if (e1Wc != 0 && e1Wc != 1 || e2Wc != 0 && e2Wc != 1 || e1.polyType != e2.polyType && this.clipType != ClipperJoinType.XOR) {
                this.addLocalMaxPoly(e1, e2, pt);
            } else {
                this.addOutPt(e1, pt);
                this.addOutPt(e2, pt);
                ClipperEdge.swapSides(e1, e2);
                ClipperEdge.swapPolyIndexes(e1, e2);
            }
        } else if (e1Contributing) {
            if (e2Wc == 0 || e2Wc == 1) {
                this.addOutPt(e1, pt);
                ClipperEdge.swapSides(e1, e2);
                ClipperEdge.swapPolyIndexes(e1, e2);
            }
        } else if (e2Contributing) {
            if (e1Wc == 0 || e1Wc == 1) {
                this.addOutPt(e2, pt);
                ClipperEdge.swapSides(e1, e2);
                ClipperEdge.swapPolyIndexes(e1, e2);
            }
        } else if ((e1Wc == 0 || e1Wc == 1) && (e2Wc == 0 || e2Wc == 1)) {
            int e1Wc2;
            switch (e1FillType2) {
                case ClipperPolyFillType.POSITIVE:
                    e1Wc2 = e1.windCnt2;
                    break;
                case ClipperPolyFillType.NEGATIVE:
                    e1Wc2 = -e1.windCnt2;
                    break;
                default:
                    e1Wc2 = Math.abs(e1.windCnt2);
            }
            int e2Wc2;
            switch (e2FillType2) {
                case ClipperPolyFillType.POSITIVE:
                    e2Wc2 = e2.windCnt2;
                    break;
                case ClipperPolyFillType.NEGATIVE:
                    e2Wc2 = -e2.windCnt2;
                    break;
                default:
                    e2Wc2 = Math.abs(e2.windCnt2);
            }
            if (e1.polyType != e2.polyType) {
                this.addLocalMinPoly(e1, e2, pt);
            } else if (e1Wc == 1 && e2Wc == 1) {
                switch (this.clipType) {
                    case ClipperJoinType.INTERSECTION:
                        if (e1Wc2 <= 0 || e2Wc2 <= 0) break;
                        this.addLocalMinPoly(e1, e2, pt);
                        break;
                    case ClipperJoinType.UNION:
                        if (e1Wc2 > 0 || e2Wc2 > 0) break;
                        this.addLocalMinPoly(e1, e2, pt);
                        break;
                    case ClipperJoinType.DIFFERENCE:
                        if ((e1.polyType != ClipperPolyType.CLIP || e1Wc2 <= 0 || e2Wc2 <= 0) && (e1.polyType != ClipperPolyType.SUBJECT || e1Wc2 > 0 || e2Wc2 > 0)) break;
                        this.addLocalMinPoly(e1, e2, pt);
                        break;
                    case ClipperJoinType.XOR:
                        this.addLocalMinPoly(e1, e2, pt);
                }
            } else {
                ClipperEdge.swapSides(e1, e2);
            }
        }
    }

    private void joinCommonEdges() {
        for (int i = 0; i < this.joins.size(); ++i) {
            ClipperJoin join = this.joins.get(i);
            ClipperOutRec firstRec = this.getOutRec(join.firstOutPt.idx);
            ClipperOutRec secondRec = this.getOutRec(join.secondOutPt.idx);
            if (firstRec.points == null) continue;
            if (secondRec.points == null || firstRec.isOpen || secondRec.isOpen) continue;
            ClipperOutRec holeStateRec = firstRec == secondRec ? firstRec : (DefaultClipper.hasFirstLeftAncestor(firstRec, secondRec) ? secondRec : (DefaultClipper.hasFirstLeftAncestor(secondRec, firstRec) ? firstRec : ClipperOutPt.getLowermostRec(firstRec, secondRec)));
            if (!DefaultClipper.joinPoints(join, firstRec, secondRec)) continue;
            if (firstRec == secondRec) {
                ClipperOutPt splitPts = join.firstOutPt;
                firstRec.points = splitPts;
                firstRec.bottomPoint = null;
                secondRec = this.createOutRec();
                splitPts = join.secondOutPt;
                secondRec.points = splitPts;
                this.updateOutPtIdxs(secondRec);
                if (DefaultClipper.isPolyInside(secondRec.points, firstRec.points)) {
                    secondRec.isHole = !firstRec.isHole;
                    secondRec.firstLeft = firstRec;
                    if (this.usingPolyTree) {
                        this.fixupFirstLeftsSplit(secondRec, firstRec);
                    }
                    if ((secondRec.isHole ^ this.reverseSolution) != (secondRec.points.area() > 0.0)) continue;
                    secondRec.points.reversePolyPtLinks();
                    continue;
                }
                if (DefaultClipper.isPolyInside(firstRec.points, secondRec.points)) {
                    secondRec.isHole = firstRec.isHole;
                    firstRec.isHole = !secondRec.isHole;
                    secondRec.firstLeft = firstRec.firstLeft;
                    firstRec.firstLeft = secondRec;
                    if (this.usingPolyTree) {
                        this.fixupFirstLeftsSplit(firstRec, secondRec);
                    }
                    if ((firstRec.isHole ^ this.reverseSolution) != (firstRec.points.area() > 0.0)) continue;
                    firstRec.points.reversePolyPtLinks();
                    continue;
                }
                secondRec.isHole = firstRec.isHole;
                secondRec.firstLeft = firstRec.firstLeft;
                if (!this.usingPolyTree) continue;
                this.fixupFirstLeftsContained(firstRec, secondRec);
                continue;
            }
            ClipperOutPt nullPts = null;
            secondRec.points = nullPts;
            secondRec.bottomPoint = null;
            secondRec.index = firstRec.index;
            firstRec.isHole = holeStateRec.isHole;
            if (holeStateRec == secondRec) {
                firstRec.firstLeft = secondRec.firstLeft;
            }
            secondRec.firstLeft = firstRec;
            if (!this.usingPolyTree) continue;
            ClipperOutRec obsoleteRec = secondRec;
            for (ClipperOutRec outRec : this.polyOuts) {
                ClipperOutRec firstLeft = ClipperOutRec.parseFirstLeft(outRec.firstLeft);
                if (outRec.points == null || firstLeft != obsoleteRec) continue;
                outRec.firstLeft = firstRec;
            }
        }
    }

    private static boolean joinPoints(ClipperJoin join, ClipperOutRec firstRec, ClipperOutRec secondRec) {
        ClipperOutPt op1 = join.firstOutPt;
        ClipperOutPt op2 = join.secondOutPt;
        boolean isHorizontal = join.firstOutPt.pt.y == join.offPt.y;
        if (isHorizontal && join.offPt.equals(join.firstOutPt.pt) && join.offPt.equals(join.secondOutPt.pt)) {
            if (firstRec != secondRec) {
                return false;
            }
            ClipperOutPt op1b = join.firstOutPt.next;
            while (op1b != op1 && op1b.pt.equals(join.offPt)) {
                op1b = op1b.next;
            }
            boolean discardLeftSide = op1b.pt.y > join.offPt.y;
            ClipperOutPt op2b = join.secondOutPt.next;
            while (op2b != op2 && op2b.pt.equals(join.offPt)) {
                op2b = op2b.next;
            }
            boolean discardRightSide = op2b.pt.y > join.offPt.y;
            if (discardLeftSide == discardRightSide) {
                return false;
            }
            if (discardLeftSide) {
                op1b = op1.duplicate(false);
                op2b = op2.duplicate(true);
                op1.prev = op2;
                op2.next = op1;
                op1b.next = op2b;
                op2b.prev = op1b;
                join.firstOutPt = op1;
                join.secondOutPt = op1b;
            } else {
                op1b = op1.duplicate(true);
                op2b = op2.duplicate(false);
                op1.next = op2;
                op2.prev = op1;
                op1b.prev = op2b;
                op2b.next = op1b;
                join.firstOutPt = op1;
                join.secondOutPt = op1b;
            }
            return true;
        }
        if (isHorizontal) {
            ClipperOutPt horzOp1b = op1;
            while (op1.prev.pt.y == op1.pt.y && op1.prev != horzOp1b && op1.prev != op2) {
                op1 = op1.prev;
            }
            while (horzOp1b.next.pt.y == horzOp1b.pt.y && horzOp1b.next != op1 && horzOp1b.next != op2) {
                horzOp1b = horzOp1b.next;
            }
            if (horzOp1b.next == op1 || horzOp1b.next == op2) {
                return false;
            }
            ClipperOutPt horzOp2b = op2;
            while (op2.prev.pt.y == op2.pt.y && op2.prev != horzOp2b && op2.prev != horzOp1b) {
                op2 = op2.prev;
            }
            while (horzOp2b.next.pt.y == horzOp2b.pt.y && horzOp2b.next != op2 && horzOp2b.next != op1) {
                horzOp2b = horzOp2b.next;
            }
            if (horzOp2b.next == op2 || horzOp2b.next == op1) {
                return false;
            }
            long[] leftHolder = new long[1];
            long[] rightHolder = new long[1];
            long a1 = op1.pt.x;
            long a2 = horzOp1b.pt.x;
            long b1 = op2.pt.x;
            long b2 = horzOp2b.pt.x;
            if (a1 < a2) {
                if (b1 < b2) {
                    leftHolder[0] = Math.max(a1, b1);
                    rightHolder[0] = Math.min(a2, b2);
                } else {
                    leftHolder[0] = Math.max(a1, b2);
                    rightHolder[0] = Math.min(a2, b1);
                }
            } else if (b1 < b2) {
                leftHolder[0] = Math.max(a2, b1);
                rightHolder[0] = Math.min(a1, b2);
            } else {
                leftHolder[0] = Math.max(a2, b2);
                rightHolder[0] = Math.min(a1, b1);
            }
            if (leftHolder[0] >= rightHolder[0]) {
                return false;
            }
            long left = leftHolder[0];
            long right = rightHolder[0];
            boolean discardLeft;
            LongPoint overlapPt;
            if (op1.pt.x >= left && op1.pt.x <= right) {
                overlapPt = new LongPoint(op1.pt);
                discardLeft = op1.pt.x > horzOp1b.pt.x;
            } else if (op2.pt.x >= left && op2.pt.x <= right) {
                overlapPt = new LongPoint(op2.pt);
                discardLeft = op2.pt.x > horzOp2b.pt.x;
            } else if (horzOp1b.pt.x >= left && horzOp1b.pt.x <= right) {
                overlapPt = new LongPoint(horzOp1b.pt);
                discardLeft = horzOp1b.pt.x > op1.pt.x;
            } else {
                overlapPt = new LongPoint(horzOp2b.pt);
                discardLeft = horzOp2b.pt.x > op2.pt.x;
            }
            join.firstOutPt = op1;
            join.secondOutPt = op2;
            boolean isDiscardLeft = discardLeft;
            LongPoint joinPt = overlapPt;
            ClipperOutPt hzOp2b = horzOp2b;
            ClipperOutPt hzOp2 = op2;
            ClipperOutPt hzOp1b = horzOp1b;
            ClipperOutPt hzOp1 = op1;
            int dir1 = hzOp1.pt.x > hzOp1b.pt.x ? ClipperDirection.RIGHT_TO_LEFT : ClipperDirection.LEFT_TO_RIGHT;
            int dir2 = hzOp2.pt.x > hzOp2b.pt.x ? ClipperDirection.RIGHT_TO_LEFT : ClipperDirection.LEFT_TO_RIGHT;
            if (dir1 == dir2) {
                return false;
            } else {
                LongPoint ptCopy;
                if (dir1 == ClipperDirection.LEFT_TO_RIGHT) {
                    while (hzOp1.next.pt.x <= joinPt.x && hzOp1.next.pt.x >= hzOp1.pt.x && hzOp1.next.pt.y == joinPt.y) {
                        hzOp1 = hzOp1.next;
                    }
                    if (isDiscardLeft && hzOp1.pt.x != joinPt.x) {
                        hzOp1 = hzOp1.next;
                    }
                    hzOp1b = hzOp1.duplicate(!isDiscardLeft);
                    if (!hzOp1b.pt.equals(joinPt)) {
                        hzOp1 = hzOp1b;
                        ptCopy = new LongPoint(joinPt);
                        hzOp1.pt = ptCopy;
                        hzOp1b = hzOp1.duplicate(!isDiscardLeft);
                    }
                } else {
                    while (hzOp1.next.pt.x >= joinPt.x && hzOp1.next.pt.x <= hzOp1.pt.x && hzOp1.next.pt.y == joinPt.y) {
                        hzOp1 = hzOp1.next;
                    }
                    if (!isDiscardLeft && hzOp1.pt.x != joinPt.x) {
                        hzOp1 = hzOp1.next;
                    }
                    hzOp1b = hzOp1.duplicate(isDiscardLeft);
                    if (!hzOp1b.pt.equals(joinPt)) {
                        hzOp1 = hzOp1b;
                        ptCopy = new LongPoint(joinPt);
                        hzOp1.pt = ptCopy;
                        hzOp1b = hzOp1.duplicate(isDiscardLeft);
                    }
                }
                if (dir2 == ClipperDirection.LEFT_TO_RIGHT) {
                    while (hzOp2.next.pt.x <= joinPt.x && hzOp2.next.pt.x >= hzOp2.pt.x && hzOp2.next.pt.y == joinPt.y) {
                        hzOp2 = hzOp2.next;
                    }
                    if (isDiscardLeft && hzOp2.pt.x != joinPt.x) {
                        hzOp2 = hzOp2.next;
                    }
                    hzOp2b = hzOp2.duplicate(!isDiscardLeft);
                    if (!hzOp2b.pt.equals(joinPt)) {
                        hzOp2 = hzOp2b;
                        ptCopy = new LongPoint(joinPt);
                        hzOp2.pt = ptCopy;
                        hzOp2b = hzOp2.duplicate(!isDiscardLeft);
                    }
                } else {
                    while (hzOp2.next.pt.x >= joinPt.x && hzOp2.next.pt.x <= hzOp2.pt.x && hzOp2.next.pt.y == joinPt.y) {
                        hzOp2 = hzOp2.next;
                    }
                    if (!isDiscardLeft && hzOp2.pt.x != joinPt.x) {
                        hzOp2 = hzOp2.next;
                    }
                    hzOp2b = hzOp2.duplicate(isDiscardLeft);
                    if (!hzOp2b.pt.equals(joinPt)) {
                        hzOp2 = hzOp2b;
                        ptCopy = new LongPoint(joinPt);
                        hzOp2.pt = ptCopy;
                        hzOp2b = hzOp2.duplicate(isDiscardLeft);
                    }
                }
                if (dir1 == ClipperDirection.LEFT_TO_RIGHT == isDiscardLeft) {
                    hzOp1.prev = hzOp2;
                    hzOp2.next = hzOp1;
                    hzOp1b.next = hzOp2b;
                    hzOp2b.prev = hzOp1b;
                } else {
                    hzOp1.next = hzOp2;
                    hzOp2.prev = hzOp1;
                    hzOp1b.prev = hzOp2b;
                    hzOp2b.next = hzOp1b;
                }
                return true;
            }
        }
        ClipperOutPt slopeOp1b = op1.next;
        while (slopeOp1b.pt.equals(op1.pt) && slopeOp1b != op1) {
            slopeOp1b = slopeOp1b.next;
        }
        boolean isFirstReversed = slopeOp1b.pt.y > op1.pt.y || !ClipperPoint.slopesEqual(op1.pt, slopeOp1b.pt, join.offPt);
        if (isFirstReversed) {
            slopeOp1b = op1.prev;
            while (slopeOp1b.pt.equals(op1.pt) && slopeOp1b != op1) {
                slopeOp1b = slopeOp1b.prev;
            }
            if (slopeOp1b.pt.y > op1.pt.y || !ClipperPoint.slopesEqual(op1.pt, slopeOp1b.pt, join.offPt)) {
                return false;
            }
        }
        ClipperOutPt slopeOp2b = op2.next;
        while (slopeOp2b.pt.equals(op2.pt) && slopeOp2b != op2) {
            slopeOp2b = slopeOp2b.next;
        }
        boolean isSecondReversed = slopeOp2b.pt.y > op2.pt.y || !ClipperPoint.slopesEqual(op2.pt, slopeOp2b.pt, join.offPt);
        if (isSecondReversed) {
            slopeOp2b = op2.prev;
            while (slopeOp2b.pt.equals(op2.pt) && slopeOp2b != op2) {
                slopeOp2b = slopeOp2b.prev;
            }
            if (slopeOp2b.pt.y > op2.pt.y || !ClipperPoint.slopesEqual(op2.pt, slopeOp2b.pt, join.offPt)) {
                return false;
            }
        }
        if (slopeOp1b == op1 || slopeOp2b == op2 || slopeOp1b == slopeOp2b || firstRec == secondRec && isFirstReversed == isSecondReversed) {
            return false;
        }
        if (isFirstReversed) {
            slopeOp1b = op1.duplicate(false);
            slopeOp2b = op2.duplicate(true);
            op1.prev = op2;
            op2.next = op1;
            slopeOp1b.next = slopeOp2b;
            slopeOp2b.prev = slopeOp1b;
            join.firstOutPt = op1;
            join.secondOutPt = slopeOp1b;
        } else {
            slopeOp1b = op1.duplicate(true);
            slopeOp2b = op2.duplicate(false);
            op1.next = op2;
            op2.prev = op1;
            slopeOp1b.prev = slopeOp2b;
            slopeOp2b.next = slopeOp1b;
            join.firstOutPt = op1;
            join.secondOutPt = slopeOp1b;
        }
        return true;
    }

    private void processHorizontal(ClipperEdge horzEdge) {
        int[] dirHolder = new int[1];
        long[] horzLeft = new long[1];
        long[] horzRight = new long[1];
        boolean isOpen = horzEdge.windDelta == 0;
        DefaultClipper.getHorzDirection(horzEdge, dirHolder, horzLeft, horzRight);
        ClipperEdge lastHorz = horzEdge;
        ClipperEdge maxPair = null;
        while (lastHorz.nextInLML != null && lastHorz.nextInLML.isHorizontal()) {
            lastHorz = lastHorz.nextInLML;
        }
        if (lastHorz.nextInLML == null) {
            maxPair = lastHorz.getMaximaPair();
        }
        ClipperScanbeam currMax = this.maximaList;
        if (currMax != null) {
            if (dirHolder[0] == ClipperDirection.LEFT_TO_RIGHT) {
                while (currMax != null && currMax.x <= horzEdge.bot.x) {
                    currMax = currMax.next;
                }
                if (currMax != null && currMax.x >= lastHorz.top.x) {
                    currMax = null;
                }
            } else {
                while (currMax.next != null && currMax.next.x < horzEdge.bot.x) {
                    currMax = currMax.next;
                }
                if (currMax.x <= lastHorz.top.x) {
                    currMax = null;
                }
            }
        }
        while (true) {
            boolean isLastHorz = horzEdge == lastHorz;
            ClipperEdge edge = horzEdge.getNextInAEL(dirHolder[0]);
            while (edge != null) {
                if (currMax != null) {
                    if (dirHolder[0] == ClipperDirection.LEFT_TO_RIGHT) {
                        while (currMax != null && currMax.x < edge.curr.x) {
                            if (horzEdge.outIdx >= 0 && !isOpen) {
                                this.addOutPt(horzEdge, new LongPoint(currMax.x, horzEdge.bot.y));
                            }
                            currMax = currMax.next;
                        }
                    } else {
                        while (currMax != null && currMax.x > edge.curr.x) {
                            if (horzEdge.outIdx >= 0 && !isOpen) {
                                this.addOutPt(horzEdge, new LongPoint(currMax.x, horzEdge.bot.y));
                            }
                            currMax = currMax.prev;
                        }
                    }
                }
                if (dirHolder[0] == ClipperDirection.LEFT_TO_RIGHT && edge.curr.x > horzRight[0] || dirHolder[0] == ClipperDirection.RIGHT_TO_LEFT && edge.curr.x < horzLeft[0] || edge.curr.x == horzEdge.top.x && horzEdge.nextInLML != null && edge.dx < horzEdge.nextInLML.dx) break;
                if (horzEdge.outIdx >= 0 && !isOpen) {
                    if (dirHolder[0] == ClipperDirection.LEFT_TO_RIGHT) {
                        this.setZ(edge.curr, horzEdge, edge);
                    } else {
                        this.setZ(edge.curr, edge, horzEdge);
                    }
                    ClipperOutPt horzOp = this.addOutPt(horzEdge, edge.curr);
                    ClipperEdge sortedEdge = this.sortedEdges;
                    while (sortedEdge != null) {
                        if (sortedEdge.outIdx >= 0 && this.horzSegmentsOverlap(horzEdge.bot.x, horzEdge.top.x, sortedEdge.bot.x, sortedEdge.top.x)) {
                            ClipperOutRec sortedOutRec = this.polyOuts.get(sortedEdge.outIdx);
                            ClipperOutPt otherOp;
                            if (sortedEdge.side == ClipperEdgeSide.LEFT) {
                                otherOp = sortedOutRec.points;
                            } else {
                                otherOp = sortedOutRec.points.prev;
                            }
                            this.addJoin(otherOp, horzOp, sortedEdge.top);
                        }
                        sortedEdge = sortedEdge.nextInSEL;
                    }
                    LongPoint horzBot = horzEdge.bot;
                    ClipperJoin ghostJoin = new ClipperJoin();
                    ghostJoin.firstOutPt = horzOp;
                    ghostJoin.offPt = new LongPoint(horzBot);
                    this.ghostJoins.add(ghostJoin);
                }
                if (edge == maxPair && isLastHorz) {
                    if (horzEdge.outIdx >= 0) {
                        this.addLocalMaxPoly(horzEdge, maxPair, horzEdge.top);
                    }
                    this.deleteFromAEL(horzEdge);
                    this.deleteFromAEL(maxPair);
                    return;
                }
                if (dirHolder[0] == ClipperDirection.LEFT_TO_RIGHT) {
                    LongPoint intersectPt = new LongPoint(edge.curr.x, horzEdge.curr.y);
                    this.intersectEdges(horzEdge, edge, intersectPt);
                } else {
                    LongPoint intersectPt = new LongPoint(edge.curr.x, horzEdge.curr.y);
                    this.intersectEdges(edge, horzEdge, intersectPt);
                }
                ClipperEdge nextEdge = edge.getNextInAEL(dirHolder[0]);
                this.swapPositionsInAEL(horzEdge, edge);
                edge = nextEdge;
            }
            if (horzEdge.nextInLML == null || !horzEdge.nextInLML.isHorizontal()) break;
            ClipperEdge[] nextHorzHolder = new ClipperEdge[]{horzEdge};
            this.updateEdgeIntoAEL(nextHorzHolder);
            horzEdge = nextHorzHolder[0];
            if (horzEdge.outIdx >= 0) {
                ClipperEdge updatedEdge = horzEdge;
                this.addOutPt(updatedEdge, updatedEdge.bot);
            }
            DefaultClipper.getHorzDirection(horzEdge, dirHolder, horzLeft, horzRight);
        }
        if (horzEdge.nextInLML != null) {
            if (horzEdge.outIdx >= 0) {
                ClipperEdge topEdge = horzEdge;
                ClipperOutPt topOp = this.addOutPt(topEdge, topEdge.top);
                ClipperEdge[] updateHolder = new ClipperEdge[]{horzEdge};
                this.updateEdgeIntoAEL(updateHolder);
                horzEdge = updateHolder[0];
                if (horzEdge.windDelta == 0) {
                    return;
                }
                ClipperEdge prevEdge = horzEdge.prevInAEL;
                ClipperEdge nextEdge = horzEdge.nextInAEL;
                if (prevEdge != null && prevEdge.curr.x == horzEdge.bot.x && prevEdge.curr.y == horzEdge.bot.y && prevEdge.windDelta != 0 && prevEdge.outIdx >= 0 && prevEdge.curr.y > prevEdge.top.y && ClipperEdge.slopesEqual(horzEdge, prevEdge)) {
                    ClipperOutPt prevEdgeOp = this.addOutPt(prevEdge, horzEdge.bot);
                    this.addJoin(topOp, prevEdgeOp, horzEdge.top);
                } else if (nextEdge != null && nextEdge.curr.x == horzEdge.bot.x && nextEdge.curr.y == horzEdge.bot.y && nextEdge.windDelta != 0 && nextEdge.outIdx >= 0 && nextEdge.curr.y > nextEdge.top.y && ClipperEdge.slopesEqual(horzEdge, nextEdge)) {
                    ClipperOutPt nextEdgeOp = this.addOutPt(nextEdge, horzEdge.bot);
                    this.addJoin(topOp, nextEdgeOp, horzEdge.top);
                }
            } else {
                ClipperEdge[] skipHolder = new ClipperEdge[]{horzEdge};
                this.updateEdgeIntoAEL(skipHolder);
                horzEdge = skipHolder[0];
            }
        } else {
            if (horzEdge.outIdx >= 0) {
                ClipperEdge finalEdge = horzEdge;
                this.addOutPt(finalEdge, finalEdge.top);
            }
            this.deleteFromAEL(horzEdge);
        }
    }

    private void processHorizontals() {
        ClipperEdge[] horzHolder = new ClipperEdge[1];
        while (this.popEdgeFromSEL(horzHolder)) {
            this.processHorizontal(horzHolder[0]);
        }
    }

    private boolean processIntersections(long topY) {
        if (this.activeEdges == null) {
            return true;
        }
        try {
            ClipperEdge nextEdge;
            if (this.activeEdges != null) {
                ClipperEdge edge = this.activeEdges;
                this.sortedEdges = edge;
                while (edge != null) {
                    edge.prevInSEL = edge.prevInAEL;
                    edge.nextInSEL = edge.nextInAEL;
                    edge.curr.x = ClipperEdge.topX(edge, topY);
                    edge = edge.nextInAEL;
                }
                boolean isModified = true;
                LongPoint[] ptHolder = new LongPoint[1];
                while (isModified && this.sortedEdges != null) {
                    isModified = false;
                    ClipperEdge clipperEdge = this.sortedEdges;
                    while (clipperEdge.nextInSEL != null) {
                        nextEdge = clipperEdge.nextInSEL;
                        if (clipperEdge.curr.x > nextEdge.curr.x) {
                            ClipperEdge edgeB = nextEdge;
                            ClipperEdge edgeA = clipperEdge;
                            ptHolder[0] = new LongPoint();
                            LongPoint intersectPt = ptHolder[0];
                            if (edgeA.dx == edgeB.dx) {
                                intersectPt.y = edgeA.curr.y;
                                intersectPt.x = ClipperEdge.topX(edgeA, intersectPt.y);
                            } else {
                                double b2;
                                double b1;
                                if (edgeA.delta.x == 0L) {
                                    intersectPt.x = edgeA.bot.x;
                                    if (edgeB.isHorizontal()) {
                                        intersectPt.y = edgeB.bot.y;
                                    } else {
                                        b2 = edgeB.bot.y - edgeB.bot.x / edgeB.dx;
                                        intersectPt.y = Math.round(intersectPt.x / edgeB.dx + b2);
                                    }
                                } else if (edgeB.delta.x == 0L) {
                                    intersectPt.x = edgeB.bot.x;
                                    if (edgeA.isHorizontal()) {
                                        intersectPt.y = edgeA.bot.y;
                                    } else {
                                        b1 = edgeA.bot.y - edgeA.bot.x / edgeA.dx;
                                        intersectPt.y = Math.round(intersectPt.x / edgeA.dx + b1);
                                    }
                                } else {
                                    b1 = edgeA.bot.x - edgeA.bot.y * edgeA.dx;
                                    b2 = edgeB.bot.x - edgeB.bot.y * edgeB.dx;
                                    double q = (b2 - b1) / (edgeA.dx - edgeB.dx);
                                    intersectPt.y = Math.round(q);
                                    intersectPt.x = Math.abs(edgeA.dx) < Math.abs(edgeB.dx) ? Math.round(edgeA.dx * q + b1) : Math.round(edgeB.dx * q + b2);
                                }
                                if (intersectPt.y < edgeA.top.y || intersectPt.y < edgeB.top.y) {
                                    intersectPt.y = edgeA.top.y > edgeB.top.y ? edgeA.top.y : edgeB.top.y;
                                    intersectPt.x = Math.abs(edgeA.dx) < Math.abs(edgeB.dx) ? ClipperEdge.topX(edgeA, intersectPt.y) : ClipperEdge.topX(edgeB, intersectPt.y);
                                }
                                if (intersectPt.y > edgeA.curr.y) {
                                    intersectPt.y = edgeA.curr.y;
                                    intersectPt.x = Math.abs(edgeA.dx) > Math.abs(edgeB.dx) ? ClipperEdge.topX(edgeB, intersectPt.y) : ClipperEdge.topX(edgeA, intersectPt.y);
                                }
                            }
                            LongPoint longPoint = ptHolder[0];
                            if (longPoint.y < topY) {
                                longPoint.x = ClipperEdge.topX(clipperEdge, topY);
                                longPoint.y = topY;
                            }
                            ClipperIntersectNode clipperIntersectNode = new ClipperIntersectNode(this);
                            clipperIntersectNode.edge1 = clipperEdge;
                            clipperIntersectNode.edge2 = nextEdge;
                            clipperIntersectNode.point = longPoint;
                            this.intersectList.add(clipperIntersectNode);
                            this.swapPositionsInSEL(clipperEdge, nextEdge);
                            isModified = true;
                            continue;
                        }
                        clipperEdge = nextEdge;
                    }
                    if (clipperEdge.prevInSEL == null) break;
                    clipperEdge.prevInSEL.nextInSEL = null;
                }
                this.sortedEdges = null;
            }
            if (this.intersectList.size() == 0) {
                return true;
            }
            if (this.intersectList.size() != 1) {
                Collections.sort(this.intersectList, this.intersectNodeComparator);
                nextEdge = this.activeEdges;
                this.sortedEdges = nextEdge;
                while (nextEdge != null) {
                    nextEdge.prevInSEL = nextEdge.prevInAEL;
                    nextEdge.nextInSEL = nextEdge.nextInAEL;
                    nextEdge = nextEdge.nextInAEL;
                }
                int nodeCount = this.intersectList.size();
                for (int j = 0; j < nodeCount; ++j) {
                    if (!this.edgesAdjacent(this.intersectList.get(j))) {
                        int swapIndex;
                        for (swapIndex = j + 1; swapIndex < nodeCount; ++swapIndex) {
                            if (this.edgesAdjacent(this.intersectList.get(swapIndex))) break;
                        }
                        if (swapIndex == nodeCount) {
                            return false;
                        }
                        ClipperIntersectNode swapNode = this.intersectList.get(j);
                        ArrayList<ClipperIntersectNode> nodeList = this.intersectList;
                        nodeList.set(j, nodeList.get(swapIndex));
                        this.intersectList.set(swapIndex, swapNode);
                    }
                    this.swapPositionsInSEL(this.intersectList.get(j).edge1, this.intersectList.get(j).edge2);
                }
            }
            for (int j = 0; j < this.intersectList.size(); ++j) {
                ClipperIntersectNode nodeAlias = this.intersectList.get(j);
                this.intersectEdges(nodeAlias.edge1, nodeAlias.edge2, nodeAlias.point);
                this.swapPositionsInAEL(nodeAlias.edge1, nodeAlias.edge2);
            }
            this.intersectList.clear();
        }
        catch (Exception e) {
            this.sortedEdges = null;
            this.intersectList.clear();
            throw new IllegalStateException("ProcessIntersections error", e);
        }
        this.sortedEdges = null;
        return true;
    }

    private void setHoleState(ClipperEdge edge, ClipperOutRec outRec) {
        edge = edge.prevInAEL;
        ClipperEdge holeEdge = null;
        while (edge != null) {
            if (edge.outIdx >= 0 && edge.windDelta != 0) {
                if (holeEdge == null) {
                    holeEdge = edge;
                } else if (holeEdge.outIdx == edge.outIdx) {
                    holeEdge = null;
                }
            }
            edge = edge.prevInAEL;
        }
        if (holeEdge == null) {
            outRec.firstLeft = null;
            outRec.isHole = false;
        } else {
            outRec.firstLeft = this.polyOuts.get(holeEdge.outIdx);
            outRec.isHole = !outRec.firstLeft.isHole;
        }
    }

    private void setZ(LongPoint pt, ClipperEdge e1, ClipperEdge e2) {
        LongPoint zSource = pt;
        if (zSource.z != 0L || this.zFillFunction == null) {
            return;
        }
        if (pt.equals(e1.bot)) {
            zSource = e1.bot;
            long zE1Bot = zSource.z;
            pt.z = zE1Bot;
        } else if (pt.equals(e1.top)) {
            zSource = e1.top;
            long zE1Top = zSource.z;
            pt.z = zE1Top;
        } else if (pt.equals(e2.bot)) {
            zSource = e2.bot;
            long zE2Bot = zSource.z;
            pt.z = zE2Bot;
        } else if (pt.equals(e2.top)) {
            zSource = e2.top;
            long zE2Top = zSource.z;
            pt.z = zE2Top;
        } else {
            this.zFillFunction.zFill(e1.bot, e1.top, e2.bot, e2.top, pt);
        }
    }

    private void swapPositionsInSEL(ClipperEdge e1, ClipperEdge e2) {
        if (e1.nextInSEL == null && e1.prevInSEL == null) {
            return;
        }
        if (e2.nextInSEL == null && e2.prevInSEL == null) {
            return;
        }
        if (e1.nextInSEL == e2) {
            ClipperEdge e2Next = e2.nextInSEL;
            if (e2Next != null) {
                e2Next.prevInSEL = e1;
            }
            ClipperEdge e1Prev = e1.prevInSEL;
            if (e1Prev != null) {
                e1Prev.nextInSEL = e2;
            }
            e2.prevInSEL = e1Prev;
            e2.nextInSEL = e1;
            e1.prevInSEL = e2;
            e1.nextInSEL = e2Next;
        } else if (e2.nextInSEL == e1) {
            ClipperEdge e1Next = e1.nextInSEL;
            if (e1Next != null) {
                e1Next.prevInSEL = e2;
            }
            ClipperEdge e2Prev = e2.prevInSEL;
            if (e2Prev != null) {
                e2Prev.nextInSEL = e1;
            }
            e1.prevInSEL = e2Prev;
            e1.nextInSEL = e2;
            e2.prevInSEL = e1;
            e2.nextInSEL = e1Next;
        } else {
            ClipperEdge oldE1Next = e1.nextInSEL;
            ClipperEdge oldE1Prev = e1.prevInSEL;
            e1.nextInSEL = e2.nextInSEL;
            if (e1.nextInSEL != null) {
                e1.nextInSEL.prevInSEL = e1;
            }
            e1.prevInSEL = e2.prevInSEL;
            if (e1.prevInSEL != null) {
                e1.prevInSEL.nextInSEL = e1;
            }
            e2.nextInSEL = oldE1Next;
            if (e2.nextInSEL != null) {
                e2.nextInSEL.prevInSEL = e2;
            }
            e2.prevInSEL = oldE1Prev;
            if (e2.prevInSEL != null) {
                e2.prevInSEL.nextInSEL = e2;
            }
        }
        if (e1.prevInSEL == null) {
            this.sortedEdges = e1;
        } else if (e2.prevInSEL == null) {
            this.sortedEdges = e2;
        }
    }

    private void updateEdgeIntoAEL(ClipperEdge[] edgeHolder) {
        ClipperEdge edge = edgeHolder[0];
        if (edge.nextInLML == null) {
            throw new IllegalStateException("UpdateEdgeIntoAEL: invalid call");
        }
        ClipperEdge aelPrev = edge.prevInAEL;
        ClipperEdge aelNext = edge.nextInAEL;
        edge.nextInLML.outIdx = edge.outIdx;
        if (aelPrev != null) {
            aelPrev.nextInAEL = edge.nextInLML;
        } else {
            this.activeEdges = edge.nextInLML;
        }
        if (aelNext != null) {
            aelNext.prevInAEL = edge.nextInLML;
        }
        edge.nextInLML.side = edge.side;
        edge.nextInLML.windDelta = edge.windDelta;
        edge.nextInLML.windCnt = edge.windCnt;
        edge.nextInLML.windCnt2 = edge.windCnt2;
        edgeHolder[0] = edge = edge.nextInLML;
        edge.setCurr(new LongPoint(edge.bot));
        edge.prevInAEL = aelPrev;
        edge.nextInAEL = aelNext;
        if (!edge.isHorizontal()) {
            this.insertScanbeam(edge.top.y);
        }
    }

    private void updateOutPtIdxs(ClipperOutRec outRec) {
        ClipperOutPt op = outRec.points;
        do {
            op.idx = outRec.index;
            op = op.prev;
        } while (op != outRec.points);
    }

    private void setWindingCount(ClipperEdge edge) {
        ClipperEdge cursor = edge.prevInAEL;
        while (cursor != null && (cursor.polyType != edge.polyType || cursor.windDelta == 0)) {
            cursor = cursor.prevInAEL;
        }
        int fillType;
        if (cursor == null) {
            fillType = edge.polyType == ClipperPolyType.SUBJECT ? this.subjFillType : this.clipFillType;
            edge.windCnt = edge.windDelta == 0 ? (fillType == ClipperPolyFillType.NEGATIVE ? -1 : 1) : edge.windDelta;
            edge.windCnt2 = 0;
            cursor = this.activeEdges;
        } else if (edge.windDelta == 0 && this.clipType != ClipperJoinType.UNION) {
            edge.windCnt = 1;
            edge.windCnt2 = cursor.windCnt2;
            cursor = cursor.nextInAEL;
        } else if (edge.isEvenOddAltFillType(this.clipFillType, this.subjFillType)) {
            if (edge.windDelta == 0) {
                fillType = 1;
                ClipperEdge scanEdge = cursor.prevInAEL;
                while (scanEdge != null) {
                    if (scanEdge.polyType == cursor.polyType && scanEdge.windDelta != 0) {
                        fillType = fillType == 0 ? 1 : 0;
                    }
                    scanEdge = scanEdge.prevInAEL;
                }
                edge.windCnt = fillType != 0 ? 0 : 1;
            } else {
                edge.windCnt = edge.windDelta;
            }
            edge.windCnt2 = cursor.windCnt2;
            cursor = cursor.nextInAEL;
        } else {
            edge.windCnt = cursor.windCnt * cursor.windDelta < 0 ? (Math.abs(cursor.windCnt) > 1 ? (cursor.windDelta * edge.windDelta < 0 ? cursor.windCnt : cursor.windCnt + edge.windDelta) : (edge.windDelta == 0 ? 1 : edge.windDelta)) : (edge.windDelta == 0 ? (cursor.windCnt < 0 ? cursor.windCnt - 1 : cursor.windCnt + 1) : (cursor.windDelta * edge.windDelta < 0 ? cursor.windCnt : cursor.windCnt + edge.windDelta));
            edge.windCnt2 = cursor.windCnt2;
            cursor = cursor.nextInAEL;
        }
        if (edge.isEvenOddFillType(this.clipFillType, this.subjFillType)) {
            while (cursor != edge) {
                if (cursor.windDelta != 0) {
                    edge.windCnt2 = edge.windCnt2 == 0 ? 1 : 0;
                }
                cursor = cursor.nextInAEL;
            }
        } else {
            while (cursor != edge) {
                edge.windCnt2 += cursor.windDelta;
                cursor = cursor.nextInAEL;
            }
        }
    }

    static final class ClipperIntersectNode {
        ClipperEdge edge1;
        ClipperEdge edge2;
        LongPoint point;

        ClipperIntersectNode(DefaultClipper owner) {
        }
    }

    public interface ClipperZFillCallback {
        void zFill(LongPoint e1Bot, LongPoint e1Top, LongPoint e2Bot, LongPoint e2Top, LongPoint pt);
    }
}
