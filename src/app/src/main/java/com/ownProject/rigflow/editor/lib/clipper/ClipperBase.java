package com.ownProject.rigflow.editor.lib.clipper;

import java.util.ArrayList;
import java.util.Iterator;

public abstract class ClipperBase implements Clipper {
    private ClipperLocalMinima minimaList;
    private ClipperLocalMinima currentLocalMinima;
    protected ClipperMaxima scanbeam;
    protected final ArrayList<ClipperOutRec> polyOuts = new ArrayList<>();
    protected ClipperEdge activeEdges;
    protected boolean hasOpenPaths;
    protected final boolean preserveCollinear;

    private static void initEdge(ClipperEdge edge, ClipperEdge nextEdge, ClipperEdge prevEdge, LongPoint point) {
        edge.next = nextEdge;
        edge.prev = prevEdge;
        edge.setCurr(new LongPoint(point));
        edge.outIdx = -1;
    }

    private static void rangeTest(LongPoint point) {
        if ((point.x > 0x3FFFFFFFL || point.y > 0x3FFFFFFFL || -point.x > 0x3FFFFFFFL || -point.y > 0x3FFFFFFFL) && (point.x > 0x3FFFFFFFFFFFFFFFL || point.y > 0x3FFFFFFFFFFFFFFFL || -point.x > 0x3FFFFFFFFFFFFFFFL || -point.y > 0x3FFFFFFFFFFFFFFFL)) {
            throw new IllegalStateException("Coordinate outside allowed range");
        }
    }

    private static ClipperEdge removeEdge(ClipperEdge edge) {
        edge.prev.next = edge.next;
        edge.next.prev = edge.prev;
        ClipperEdge next = edge.next;
        edge.prev = null;
        return next;
    }

    protected ClipperBase(boolean preserveCollinear) {
        this.preserveCollinear = preserveCollinear;
        this.minimaList = null;
        this.currentLocalMinima = null;
        this.hasOpenPaths = false;
    }

    public final boolean addPath(ClipperPath clipperPath, ClipperPolyType polyType, boolean closed) {
        int highIndex = 0;
        if (!closed && polyType == ClipperPolyType.CLIP) {
            throw new IllegalStateException("AddPath: Open paths must be subject.");
        }
        if (closed) {
            for (highIndex = clipperPath.size() - 1; highIndex > 0 && clipperPath.get(highIndex).equals(clipperPath.get(0)); --highIndex) {
            }
        }
        while (highIndex > 0 && clipperPath.get(highIndex).equals(clipperPath.get(highIndex - 1))) {
            --highIndex;
        }
        if (closed && highIndex < 2 || !closed && highIndex < 1) {
            return false;
        }
        ArrayList<ClipperEdge> edges = new ArrayList<>(highIndex + 1);
        for (int i = 0; i <= highIndex; ++i) {
            edges.add(new ClipperEdge());
        }
        edges.get(1).setCurr(new LongPoint(clipperPath.get(1)));
        ClipperBase.rangeTest(clipperPath.get(0));
        ClipperBase.rangeTest(clipperPath.get(highIndex));
        ClipperBase.initEdge(edges.get(0), edges.get(1), edges.get(highIndex), clipperPath.get(0));
        ClipperBase.initEdge(edges.get(highIndex), edges.get(0), edges.get(highIndex - 1), clipperPath.get(highIndex));
        --highIndex;
        while (highIndex >= 1) {
            ClipperBase.rangeTest(clipperPath.get(highIndex));
            ClipperBase.initEdge(edges.get(highIndex), edges.get(highIndex + 1), edges.get(highIndex - 1), clipperPath.get(highIndex));
            --highIndex;
        }
        ClipperEdge startEdge;
        ClipperEdge edge = startEdge = edges.get(0);
        ClipperEdge loopStop = startEdge;
        while (true) {
            if (edge.curr.equals(edge.next.curr) && (closed || !edge.next.equals(startEdge))) {
                if (edge == edge.next) break;
                if (edge == startEdge) {
                    startEdge = edge.next;
                }
                loopStop = edge = ClipperBase.removeEdge(edge);
                continue;
            }
            if (edge.prev == edge.next) break;
            if (closed && ClipperPoint.slopesEqual(edge.prev.curr, edge.curr, edge.next.curr)) {
                if (!this.preserveCollinear || !ClipperPoint.isPt2BetweenPt1AndPt3(edge.prev.curr, edge.curr, edge.next.curr)) {
                    if (edge == startEdge) {
                        startEdge = edge.next;
                    }
                    loopStop = edge = ClipperBase.removeEdge(edge).prev;
                    continue;
                }
            }
            edge = edge.next;
            if (edge == loopStop || !closed && edge.next == startEdge) break;
        }
        if (!closed) {
            if (edge == edge.next) return false;
        }
        if (closed && edge.prev == edge.next) {
            return false;
        }
        if (!closed) {
            this.hasOpenPaths = true;
            startEdge.prev.outIdx = -2;
        }
        edge = startEdge;
        boolean isFlat = true;
        do {
            if (edge.curr.y >= edge.next.curr.y) {
                edge.setBot(new LongPoint(edge.curr));
                edge.setTop(new LongPoint(edge.next.curr));
            } else {
                edge.setTop(new LongPoint(edge.curr));
                edge.setBot(new LongPoint(edge.next.curr));
            }
            edge.delta.x = edge.top.x - edge.bot.x;
            edge.delta.y = edge.top.y - edge.bot.y;
            edge.dx = edge.delta.y == 0L ? -3.4E38 : (double)edge.delta.x / (double)edge.delta.y;
            edge.polyType = polyType;
            edge = edge.next;
            if (!isFlat || edge.curr.y == startEdge.curr.y) continue;
            isFlat = false;
        } while (edge != startEdge);
        if (isFlat) {
            if (closed) {
                return false;
            }
            edge.prev.outIdx = -2;
            ClipperLocalMinima clipperLocalMinima = new ClipperLocalMinima(this);
            clipperLocalMinima.next = null;
            clipperLocalMinima.y = edge.bot.y;
            clipperLocalMinima.leftBound = null;
            clipperLocalMinima.rightBound = edge;
            clipperLocalMinima.rightBound.side = ClipperEdgeSide.RIGHT;
            clipperLocalMinima.rightBound.windDelta = 0;
            while (true) {
                if (edge.bot.x != edge.prev.top.x) {
                    edge.reverseHorizontal();
                }
                if (edge.next.outIdx == -2) break;
                edge.nextInLML = edge.next;
                edge = edge.next;
            }
            this.insertLocalMinima(clipperLocalMinima);
            return true;
        }
        ClipperEdge firstLocMin = null;
        if (edge.prev.bot.equals(edge.prev.top)) {
            edge = edge.next;
        }
        ClipperEdge locMin;
        while ((locMin = edge.findNextLocMin()) != firstLocMin) {
            if (firstLocMin == null) {
                firstLocMin = locMin;
            }
            ClipperLocalMinima clipperLocalMinima = new ClipperLocalMinima(this);
            clipperLocalMinima.next = null;
            clipperLocalMinima.y = locMin.bot.y;
            boolean leftBoundIsForward;
            if (locMin.dx < locMin.prev.dx) {
                clipperLocalMinima.leftBound = locMin.prev;
                clipperLocalMinima.rightBound = locMin;
                leftBoundIsForward = false;
            } else {
                clipperLocalMinima.leftBound = locMin;
                clipperLocalMinima.rightBound = locMin.prev;
                leftBoundIsForward = true;
            }
            clipperLocalMinima.leftBound.side = ClipperEdgeSide.LEFT;
            clipperLocalMinima.rightBound.side = ClipperEdgeSide.RIGHT;
            clipperLocalMinima.leftBound.windDelta = !closed ? 0 : (clipperLocalMinima.leftBound.next == clipperLocalMinima.rightBound ? -1 : 1);
            clipperLocalMinima.rightBound.windDelta = -clipperLocalMinima.leftBound.windDelta;
            edge = this.processBound(clipperLocalMinima.leftBound, leftBoundIsForward);
            if (edge.outIdx == -2) {
                edge = this.processBound(edge, leftBoundIsForward);
            }
            ClipperEdge rightBoundEdge = this.processBound(clipperLocalMinima.rightBound, !leftBoundIsForward);
            if (rightBoundEdge.outIdx == -2) {
                rightBoundEdge = this.processBound(rightBoundEdge, !leftBoundIsForward);
            }
            if (clipperLocalMinima.leftBound.outIdx == -2) {
                clipperLocalMinima.leftBound = null;
            } else if (clipperLocalMinima.rightBound.outIdx == -2) {
                clipperLocalMinima.rightBound = null;
            }
            this.insertLocalMinima(clipperLocalMinima);
            if (leftBoundIsForward) continue;
            edge = rightBoundEdge;
        }
        return true;
    }

    public final boolean addPaths(ClipperPaths clipperPaths, ClipperPolyType polyType, boolean closed) {
        boolean result = false;
        Iterator<ClipperPath> iterator = clipperPaths.iterator();
        while (iterator.hasNext()) {
            ClipperPath path = iterator.next();
            if (!this.addPath(path, polyType, closed)) continue;
            result = true;
        }
        return result;
    }

    private void insertLocalMinima(ClipperLocalMinima newMinima) {
        if (this.minimaList == null) {
            this.minimaList = newMinima;
        } else if (newMinima.y >= this.minimaList.y) {
            newMinima.next = this.minimaList;
            this.minimaList = newMinima;
        } else {
            ClipperLocalMinima current = this.minimaList;
            while (current.next != null && newMinima.y < current.next.y) {
                current = current.next;
            }
            newMinima.next = current.next;
            current.next = newMinima;
        }
    }

    protected final boolean popLocalMinima(long y, ClipperLocalMinima[] current) {
        current[0] = this.currentLocalMinima;
        if (this.currentLocalMinima != null && this.currentLocalMinima.y == y) {
            this.currentLocalMinima = this.currentLocalMinima.next;
            return true;
        }
        return false;
    }

    private ClipperEdge processBound(ClipperEdge edge, boolean leftBoundIsForward) {
        ClipperEdge result = edge;
        if (result.outIdx == -2) {
            edge = result;
            if (leftBoundIsForward) {
                while (edge.top.y == edge.next.bot.y) {
                    edge = edge.next;
                }
                while (edge != result && edge.dx == -3.4E38) {
                    edge = edge.prev;
                }
            } else {
                while (edge.top.y == edge.prev.bot.y) {
                    edge = edge.prev;
                }
                while (edge != result && edge.dx == -3.4E38) {
                    edge = edge.next;
                }
            }
            if (edge == result) {
                result = leftBoundIsForward ? edge.next : edge.prev;
            } else {
                edge = leftBoundIsForward ? result.next : result.prev;
                ClipperLocalMinima minima = new ClipperLocalMinima(this);
                minima.next = null;
                minima.y = edge.bot.y;
                minima.leftBound = null;
                minima.rightBound = edge;
                edge.windDelta = 0;
                result = this.processBound(edge, leftBoundIsForward);
                this.insertLocalMinima(minima);
            }
            return result;
        }
        ClipperEdge startEdge;
        if (edge.dx == -3.4E38) {
            startEdge = leftBoundIsForward ? edge.prev : edge.next;
            if (startEdge.dx == -3.4E38) {
                if (startEdge.bot.x != edge.bot.x && startEdge.top.x != edge.bot.x) {
                    edge.reverseHorizontal();
                }
            } else if (startEdge.bot.x != edge.bot.x) {
                edge.reverseHorizontal();
            }
        }
        startEdge = edge;
        if (leftBoundIsForward) {
            while (result.top.y == result.next.bot.y && result.next.outIdx != -2) {
                result = result.next;
            }
            if (result.dx == -3.4E38 && result.next.outIdx != -2) {
                ClipperEdge horzEdge = result;
                while (horzEdge.prev.dx == -3.4E38) {
                    horzEdge = horzEdge.prev;
                }
                if (horzEdge.prev.top.x > result.next.top.x) {
                    result = horzEdge.prev;
                }
            }
            while (edge != result) {
                edge.nextInLML = edge.next;
                if (edge.dx == -3.4E38 && edge != startEdge && edge.bot.x != edge.prev.top.x) {
                    edge.reverseHorizontal();
                }
                edge = edge.next;
            }
            if (edge.dx == -3.4E38 && edge != startEdge && edge.bot.x != edge.prev.top.x) {
                edge.reverseHorizontal();
            }
            result = result.next;
        } else {
            while (result.top.y == result.prev.bot.y && result.prev.outIdx != -2) {
                result = result.prev;
            }
            if (result.dx == -3.4E38 && result.prev.outIdx != -2) {
                ClipperEdge horzEdgeBack = result;
                while (horzEdgeBack.next.dx == -3.4E38) {
                    horzEdgeBack = horzEdgeBack.next;
                }
                if (horzEdgeBack.next.top.x == result.prev.top.x || horzEdgeBack.next.top.x > result.prev.top.x) {
                    result = horzEdgeBack.next;
                }
            }
            while (edge != result) {
                edge.nextInLML = edge.prev;
                if (edge.dx == -3.4E38 && edge != startEdge && edge.bot.x != edge.next.top.x) {
                    edge.reverseHorizontal();
                }
                edge = edge.prev;
            }
            if (edge.dx == -3.4E38 && edge != startEdge && edge.bot.x != edge.next.top.x) {
                edge.reverseHorizontal();
            }
            result = result.prev;
        }
        return result;
    }

    protected final void reset() {
        this.currentLocalMinima = this.minimaList;
        if (this.currentLocalMinima == null) {
            return;
        }
        this.scanbeam = null;
        ClipperLocalMinima minima = this.minimaList;
        while (minima != null) {
            this.insertScanbeam(minima.y);
            ClipperEdge edge = minima.leftBound;
            if (edge != null) {
                edge.setCurr(new LongPoint(edge.bot));
                edge.outIdx = -1;
            }
            edge = minima.rightBound;
            if (edge != null) {
                edge.setCurr(new LongPoint(edge.bot));
                edge.outIdx = -1;
            }
            minima = minima.next;
        }
        this.activeEdges = null;
    }

    protected final void insertScanbeam(long y) {
        if (this.scanbeam == null) {
            this.scanbeam = new ClipperMaxima(this);
            this.scanbeam.next = null;
            this.scanbeam.y = y;
        } else if (y > this.scanbeam.y) {
            ClipperMaxima newHead = new ClipperMaxima(this);
            newHead.y = y;
            newHead.next = this.scanbeam;
            this.scanbeam = newHead;
        } else {
            ClipperMaxima current = this.scanbeam;
            while (current.next != null && y <= current.next.y) {
                current = current.next;
            }
            if (y == current.y) {
                return;
            }
            ClipperMaxima newBeam = new ClipperMaxima(this);
            newBeam.y = y;
            newBeam.next = current.next;
            current.next = newBeam;
        }
    }

    protected final boolean popScanbeam(long[] y) {
        if (this.scanbeam == null) {
            y[0] = 0L;
            return false;
        }
        y[0] = this.scanbeam.y;
        this.scanbeam = this.scanbeam.next;
        return true;
    }

    protected final boolean localMinimaPending() {
        return this.currentLocalMinima != null;
    }

    protected final ClipperOutRec createOutRec() {
        ClipperOutRec outRec = new ClipperOutRec();
        outRec.index = -1;
        outRec.isHole = false;
        outRec.isOpen = false;
        outRec.firstLeft = null;
        outRec.points = null;
        outRec.bottomPoint = null;
        outRec.polyNode = null;
        this.polyOuts.add(outRec);
        outRec.index = this.polyOuts.size() - 1;
        return outRec;
    }

    protected final void swapPositionsInAEL(ClipperEdge edge1, ClipperEdge edge2) {
        if (edge1.nextInAEL == edge1.prevInAEL || edge2.nextInAEL == edge2.prevInAEL) {
            return;
        }
        if (edge1.nextInAEL == edge2) {
            ClipperEdge next = edge2.nextInAEL;
            if (next != null) {
                next.prevInAEL = edge1;
            }
            ClipperEdge prev = edge1.prevInAEL;
            if (prev != null) {
                prev.nextInAEL = edge2;
            }
            edge2.prevInAEL = prev;
            edge2.nextInAEL = edge1;
            edge1.prevInAEL = edge2;
            edge1.nextInAEL = next;
        } else if (edge2.nextInAEL == edge1) {
            ClipperEdge nextEdge = edge1.nextInAEL;
            if (nextEdge != null) {
                nextEdge.prevInAEL = edge2;
            }
            ClipperEdge prevEdge = edge2.prevInAEL;
            if (prevEdge != null) {
                prevEdge.nextInAEL = edge1;
            }
            edge1.prevInAEL = prevEdge;
            edge1.nextInAEL = edge2;
            edge2.prevInAEL = edge1;
            edge2.nextInAEL = nextEdge;
        } else {
            ClipperEdge oldNext = edge1.nextInAEL;
            ClipperEdge oldPrev = edge1.prevInAEL;
            edge1.nextInAEL = edge2.nextInAEL;
            if (edge1.nextInAEL != null) {
                edge1.nextInAEL.prevInAEL = edge1;
            }
            edge1.prevInAEL = edge2.prevInAEL;
            if (edge1.prevInAEL != null) {
                edge1.prevInAEL.nextInAEL = edge1;
            }
            edge2.nextInAEL = oldNext;
            if (edge2.nextInAEL != null) {
                edge2.nextInAEL.prevInAEL = edge2;
            }
            edge2.prevInAEL = oldPrev;
            if (edge2.prevInAEL != null) {
                edge2.prevInAEL.nextInAEL = edge2;
            }
        }
        if (edge1.prevInAEL == null) {
            this.activeEdges = edge1;
        } else if (edge2.prevInAEL == null) {
            this.activeEdges = edge2;
        }
    }

    protected final void deleteFromAEL(ClipperEdge edge) {
        ClipperEdge prevEdge = edge.prevInAEL;
        ClipperEdge nextEdge = edge.nextInAEL;
        if (prevEdge == null && nextEdge == null && edge != this.activeEdges) {
            return;
        }
        if (prevEdge != null) {
            prevEdge.nextInAEL = nextEdge;
        } else {
            this.activeEdges = nextEdge;
        }
        if (nextEdge != null) {
            nextEdge.prevInAEL = prevEdge;
        }
        edge.nextInAEL = null;
        edge.prevInAEL = null;
    }
}

