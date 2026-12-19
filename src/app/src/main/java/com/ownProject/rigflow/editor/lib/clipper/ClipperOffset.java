package com.ownProject.rigflow.editor.lib.clipper;

import java.util.ArrayList;
import java.util.Collections;

public final class ClipperOffset {
    private ClipperPaths destPolys;
    private ClipperPath srcPoly;
    private ClipperPath destPoly;
    private final ArrayList<ClipperDoublePoint> normals;
    private double delta;
    private double inA;
    private double sin;
    private double cos;
    private double miterLim;
    private double stepsPerRad;
    private LongPoint lowest;
    private final ClipperPolyNode polyNodes;
    private final double arcTolerance;
    private final double miterLimit;

    public ClipperOffset() {
        this(2.0, 0.25);
    }

    private ClipperOffset(double miterLimit, double arcTolerance) {
        this.miterLimit = miterLimit;
        this.arcTolerance = arcTolerance;
        this.lowest = new LongPoint();
        this.lowest.x = -1L;
        this.polyNodes = new ClipperPolyNode();
        this.normals = new ArrayList<>();
    }

    public void addPath(ClipperPath path, int joinType, int endType) {
        int highIndex = path.size() - 1;
        if (highIndex < 0) {
            return;
        }
        ClipperPolyNode newNode = new ClipperPolyNode();
        newNode.joinType = joinType;
        newNode.endType = endType;
        if (endType == ClipperEndType.CLOSED_LINE || endType == ClipperEndType.CLOSED_POLYGON) {
            while (highIndex > 0 && path.get(0) == path.get(highIndex)) {
                --highIndex;
            }
        }
        newNode.polygon.add(path.get(0));
        int lastIndex = 0;
        int lowestIndex = 0;
        for (int i = 1; i <= highIndex; ++i) {
            if (newNode.polygon.get(lastIndex) == path.get(i)) continue;
            ++lastIndex;
            newNode.polygon.add(path.get(i));
            if (path.get(i).y <= newNode.polygon.get(lowestIndex).y) {
                if (path.get(i).y != newNode.polygon.get(lowestIndex).y) continue;
                if (path.get(i).x >= newNode.polygon.get(lowestIndex).x) continue;
            }
            lowestIndex = lastIndex;
        }
        if (endType == ClipperEndType.CLOSED_POLYGON && lastIndex < 2) {
            return;
        }
        ClipperPolyNode rootNode = this.polyNodes;
        int childIndex = rootNode.children.size();
        rootNode.children.add(newNode);
        newNode.parent = rootNode;
        newNode.index = childIndex;
        if (endType != ClipperEndType.CLOSED_POLYGON) {
            return;
        }
        if (this.lowest.x < 0L) {
            this.lowest = new LongPoint(this.polyNodes.children.size() - 1, lowestIndex);
            return;
        }
        LongPoint longPoint = this.polyNodes.children.get((int)this.lowest.x).polygon.get((int)this.lowest.y);
        if (newNode.polygon.get(lowestIndex).y <= longPoint.y) {
            if (newNode.polygon.get(lowestIndex).y != longPoint.y) return;
            if (newNode.polygon.get(lowestIndex).x >= longPoint.x) return;
        }
        this.lowest = new LongPoint(this.polyNodes.children.size() - 1, lowestIndex);
    }

    private void doMiter(int j, int k, double r) {
        double q = this.delta / r;
        this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(j).x + (this.normals.get(k).getX() + this.normals.get(j).getX()) * q), Math.round(this.srcPoly.get(j).y + (this.normals.get(k).getY() + this.normals.get(j).getY()) * q)));
    }

    private void doRound(int j, int k) {
        double angle = Math.atan2(this.inA, this.normals.get(k).getX() * this.normals.get(j).getX() + this.normals.get(k).getY() * this.normals.get(j).getY());
        int steps = Math.max((int)Math.round(this.stepsPerRad * Math.abs(angle)), 1);
        double x = this.normals.get(k).getX();
        double y = this.normals.get(k).getY();
        for (k = 0; k < steps; ++k) {
            this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(j).x + x * this.delta), Math.round(this.srcPoly.get(j).y + y * this.delta)));
            double prevX = x;
            x = x * this.cos - this.sin * y;
            y = prevX * this.sin + y * this.cos;
        }
        this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(j).x + this.normals.get(j).getX() * this.delta), Math.round(this.srcPoly.get(j).y + this.normals.get(j).getY() * this.delta)));
    }

    private void doSquare(int j, int k) {
        double prevNormalX = this.normals.get(k).getX();
        double prevNormalY = this.normals.get(k).getY();
        double normalX = this.normals.get(j).getX();
        double normalY = this.normals.get(j).getY();
        double pointX = this.srcPoly.get(j).x;
        double pointY = this.srcPoly.get(j).y;
        double dx = Math.tan(Math.atan2(this.inA, prevNormalX * normalX + prevNormalY * normalY) / 4.0);
        this.destPoly.add(new LongPoint(Math.round(pointX + this.delta * (prevNormalX - prevNormalY * dx)), Math.round(pointY + this.delta * (prevNormalY + prevNormalX * dx)), 0L));
        this.destPoly.add(new LongPoint(Math.round(pointX + this.delta * (normalX + normalY * dx)), Math.round(pointY + this.delta * (normalY - normalX * dx)), 0L));
    }

    public boolean execute(ClipperPaths solution, double distance) {
        solution.clear();
        if (this.lowest.x >= 0L && !this.polyNodes.children.get((int)this.lowest.x).polygon.orientation()) {
            for (int i = 0; i < this.polyNodes.children.size(); ++i) {
                ClipperPolyNode child = this.polyNodes.children.get(i);
                if (child.endType != ClipperEndType.CLOSED_POLYGON) {
                    if (child.endType != ClipperEndType.CLOSED_LINE) continue;
                    if (!child.polygon.orientation()) continue;
                }
                Collections.reverse(child.polygon);
            }
        } else {
            for (int i = 0; i < this.polyNodes.children.size(); ++i) {
                ClipperPolyNode child = this.polyNodes.children.get(i);
                if (child.endType == ClipperEndType.CLOSED_LINE && !child.polygon.orientation()) {
                    Collections.reverse(child.polygon);
                }
            }
        }
        double offsetDelta = distance;
        this.destPolys = new ClipperPaths();
        this.delta = offsetDelta;
        if (offsetDelta > -1.0E-20 && offsetDelta < 1.0E-20) {
            for (int i = 0; i < this.polyNodes.children.size(); ++i) {
                ClipperPolyNode closedNode = this.polyNodes.children.get(i);
                if (closedNode.endType == ClipperEndType.CLOSED_POLYGON) {
                    this.destPolys.add(closedNode.polygon);
                }
            }
        } else {
            this.miterLim = this.miterLimit > 2.0 ? 2.0 / (this.miterLimit * this.miterLimit) : 0.5;
            double tolerance = this.arcTolerance <= 0.0 ? 0.25 : (this.arcTolerance > Math.abs(offsetDelta) * 0.25 ? Math.abs(offsetDelta) * 0.25 : this.arcTolerance);
            double steps = Math.PI / Math.acos(1.0 - tolerance / Math.abs(offsetDelta));
            this.sin = Math.sin(Math.PI * 2 / steps);
            this.cos = Math.cos(Math.PI * 2 / steps);
            this.stepsPerRad = steps / (Math.PI * 2);
            if (offsetDelta < 0.0) {
                this.sin = -this.sin;
            }
            for (int nodeIndex = 0; nodeIndex < this.polyNodes.children.size(); ++nodeIndex) {
                ClipperPolyNode currentNode = this.polyNodes.children.get(nodeIndex);
                this.srcPoly = currentNode.polygon;
                int pointCount = this.srcPoly.size();
                if (pointCount == 0) continue;
                if (offsetDelta <= 0.0) {
                    if (pointCount < 3) continue;
                    if (currentNode.endType != ClipperEndType.CLOSED_POLYGON) continue;
                }
                this.destPoly = new ClipperPath();
                if (pointCount == 1) {
                    if (currentNode.joinType == ClipperOffsetJoinType.ROUND) {
                        double x = 1.0;
                        double y = 0.0;
                        for (int step = 1; step <= steps; ++step) {
                            this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(0).x + x * offsetDelta), Math.round(this.srcPoly.get(0).y + y * offsetDelta)));
                            double prevX = x;
                            x = x * this.cos - this.sin * y;
                            y = prevX * this.sin + y * this.cos;
                        }
                    } else {
                        double x = -1.0;
                        double y = -1.0;
                        for (int step = 0; step < 4; ++step) {
                            this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(0).x + x * offsetDelta), Math.round(this.srcPoly.get(0).y + y * offsetDelta)));
                            if (x < 0.0) {
                                x = 1.0;
                                continue;
                            }
                            if (y < 0.0) {
                                y = 1.0;
                                continue;
                            }
                            x = -1.0;
                        }
                    }
                    this.destPolys.add(this.destPoly);
                    continue;
                }
                this.normals.clear();
                for (int normalIndex = 0; normalIndex < pointCount - 1; ++normalIndex) {
                    this.normals.add(ClipperPoint.getUnitNormal(this.srcPoly.get(normalIndex), this.srcPoly.get(normalIndex + 1)));
                }
                if (currentNode.endType == ClipperEndType.CLOSED_LINE || currentNode.endType == ClipperEndType.CLOSED_POLYGON) {
                    this.normals.add(ClipperPoint.getUnitNormal(this.srcPoly.get(pointCount - 1), this.srcPoly.get(0)));
                } else {
                    this.normals.add(new ClipperDoublePoint(this.normals.get(pointCount - 2)));
                }
                if (currentNode.endType == ClipperEndType.CLOSED_POLYGON) {
                    int[] polygonPrev = new int[]{pointCount - 1};
                    for (int pointIndex = 0; pointIndex < pointCount; ++pointIndex) {
                        this.offsetPoint(pointIndex, polygonPrev, currentNode.joinType);
                    }
                } else if (currentNode.endType == ClipperEndType.CLOSED_LINE) {
                    int[] linePrev = new int[]{pointCount - 1};
                    for (int pointIndex = 0; pointIndex < pointCount; ++pointIndex) {
                        this.offsetPoint(pointIndex, linePrev, currentNode.joinType);
                    }
                    this.destPolys.add(this.destPoly);
                    this.destPoly = new ClipperPath();
                    ClipperDoublePoint lastNormal = this.normals.get(pointCount - 1);
                    for (int reverseIndex = pointCount - 1; reverseIndex > 0; --reverseIndex) {
                        this.normals.set(reverseIndex, new ClipperDoublePoint(-this.normals.get(reverseIndex - 1).getX(), -this.normals.get(reverseIndex - 1).getY()));
                    }
                    this.normals.set(0, new ClipperDoublePoint(-lastNormal.getX(), -lastNormal.getY(), 0.0));
                    linePrev[0] = 0;
                    for (int reverseIndex = pointCount - 1; reverseIndex >= 0; --reverseIndex) {
                        this.offsetPoint(reverseIndex, linePrev, currentNode.joinType);
                    }
                } else {
                    int[] openPrev = new int[1];
                    for (int pointIndex = 1; pointIndex < pointCount - 1; ++pointIndex) {
                        this.offsetPoint(pointIndex, openPrev, currentNode.joinType);
                    }
                    int endIndex = pointCount - 1;
                    if (currentNode.endType == ClipperEndType.OPEN_BUTT) {
                        this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(endIndex).x + this.normals.get(endIndex).getX() * offsetDelta), Math.round(this.srcPoly.get(endIndex).y + this.normals.get(endIndex).getY() * offsetDelta), 0L));
                        this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(endIndex).x - this.normals.get(endIndex).getX() * offsetDelta), Math.round(this.srcPoly.get(endIndex).y - this.normals.get(endIndex).getY() * offsetDelta), 0L));
                    } else {
                        openPrev[0] = pointCount - 2;
                        this.inA = 0.0;
                        this.normals.set(endIndex, new ClipperDoublePoint(-this.normals.get(endIndex).getX(), -this.normals.get(endIndex).getY()));
                        if (currentNode.endType == ClipperEndType.OPEN_SQUARE) {
                            this.doSquare(endIndex, openPrev[0]);
                        } else {
                            this.doRound(endIndex, openPrev[0]);
                        }
                    }
                    for (int i = pointCount - 1; i > 0; --i) {
                        this.normals.set(i, new ClipperDoublePoint(-this.normals.get(i - 1).getX(), -this.normals.get(i - 1).getY()));
                    }
                    this.normals.set(0, new ClipperDoublePoint(-this.normals.get(1).getX(), -this.normals.get(1).getY()));
                    openPrev[0] = pointCount - 1;
                    for (int i = openPrev[0] - 1; i > 0; --i) {
                        this.offsetPoint(i, openPrev, currentNode.joinType);
                    }
                    if (currentNode.endType == ClipperEndType.OPEN_BUTT) {
                        this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(0).x - this.normals.get(0).getX() * offsetDelta), Math.round(this.srcPoly.get(0).y - this.normals.get(0).getY() * offsetDelta)));
                        this.destPoly.add(new LongPoint(Math.round(this.srcPoly.get(0).x + this.normals.get(0).getX() * offsetDelta), Math.round(this.srcPoly.get(0).y + this.normals.get(0).getY() * offsetDelta)));
                    } else {
                        openPrev[0] = 1;
                        this.inA = 0.0;
                        if (currentNode.endType == ClipperEndType.OPEN_SQUARE) {
                            this.doSquare(0, 1);
                        } else {
                            this.doRound(0, 1);
                        }
                    }
                }
                this.destPolys.add(this.destPoly);
            }
        }
        DefaultClipper clipper = new DefaultClipper(1);
        clipper.addPaths(this.destPolys, ClipperPolyType.SUBJECT, true);
        if (distance > 0.0) {
            return clipper.execute(ClipperJoinType.UNION, solution, ClipperPolyFillType.POSITIVE, ClipperPolyFillType.POSITIVE);
        }
        ClipperLongRect bounds = this.destPolys.getBounds();
        ClipperPath outer = new ClipperPath(4);
        outer.add(new LongPoint(bounds.left - 10L, bounds.bottom + 10L, 0L));
        outer.add(new LongPoint(bounds.right + 10L, bounds.bottom + 10L, 0L));
        outer.add(new LongPoint(bounds.right + 10L, bounds.top - 10L, 0L));
        outer.add(new LongPoint(bounds.left - 10L, bounds.top - 10L, 0L));
        clipper.addPath(outer, ClipperPolyType.SUBJECT, true);
        boolean result = clipper.execute(ClipperJoinType.UNION, solution, ClipperPolyFillType.NEGATIVE, ClipperPolyFillType.NEGATIVE);
        if (solution.size() > 0) {
            solution.remove(0);
        }
        return result;
    }

    private void offsetPoint(int j, int[] kHolder, int joinType) {
        int k = kHolder[0];
        double prevNormalX = this.normals.get(k).getX();
        double prevNormalY = this.normals.get(k).getY();
        double normalY = this.normals.get(j).getY();
        double normalX = this.normals.get(j).getX();
        long pointX = this.srcPoly.get(j).x;
        long pointY = this.srcPoly.get(j).y;
        this.inA = prevNormalX * normalY - normalX * prevNormalY;
        double cosA;
        if (Math.abs(this.inA * this.delta) < 1.0) {
            cosA = prevNormalX * normalX + normalY * prevNormalY;
            if (cosA > 0.0) {
                this.destPoly.add(new LongPoint(Math.round(pointX + prevNormalX * this.delta), Math.round(pointY + prevNormalY * this.delta), 0L));
                return;
            }
        } else if (this.inA > 1.0) {
            this.inA = 1.0;
        } else if (this.inA < -1.0) {
            this.inA = -1.0;
        }
        if (this.inA * this.delta < 0.0) {
            this.destPoly.add(new LongPoint(Math.round(pointX + prevNormalX * this.delta), Math.round(pointY + prevNormalY * this.delta)));
            this.destPoly.add(this.srcPoly.get(j));
            this.destPoly.add(new LongPoint(Math.round(pointX + normalX * this.delta), Math.round(pointY + normalY * this.delta)));
        } else {
            switch (joinType) {
                case ClipperOffsetJoinType.MITER:
                    cosA = 1.0 + normalX * prevNormalX + normalY * prevNormalY;
                    if (cosA >= this.miterLim) {
                        this.doMiter(j, k, cosA);
                        break;
                    }
                    this.doSquare(j, k);
                    break;
                case ClipperOffsetJoinType.SQUARE:
                    this.doSquare(j, k);
                    break;
                case ClipperOffsetJoinType.ROUND:
                    this.doRound(j, k);
            }
        }
        kHolder[0] = j;
    }
}

