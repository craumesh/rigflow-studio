package com.ownProject.rigflow.editor.lib.clipper;

final class ClipperEdge {
    final LongPoint bot;
    final LongPoint curr;
    final LongPoint top;
    final LongPoint delta = new LongPoint();
    double dx;
    ClipperPolyType polyType;
    ClipperEdgeSide side;
    int windDelta;
    int windCnt;
    int windCnt2;
    int outIdx;
    ClipperEdge next;
    ClipperEdge prev;
    ClipperEdge nextInLML;
    ClipperEdge nextInAEL;
    ClipperEdge prevInAEL;
    ClipperEdge nextInSEL;
    ClipperEdge prevInSEL;

    static boolean doesE2InsertBeforeE1(ClipperEdge edge1, ClipperEdge edge2) {
        if (edge2.curr.x == edge1.curr.x) {
            if (edge2.top.y > edge1.top.y) {
                return edge2.top.x < ClipperEdge.topX(edge1, edge2.top.y);
            }
            return edge1.top.x > ClipperEdge.topX(edge2, edge1.top.y);
        }
        return edge2.curr.x < edge1.curr.x;
    }

    static boolean slopesEqual(ClipperEdge edge1, ClipperEdge edge2) {
        return edge1.delta.y * edge2.delta.x == edge1.delta.x * edge2.delta.y;
    }

    static void swapPolyIndexes(ClipperEdge edge1, ClipperEdge edge2) {
        int firstOutIdx = edge1.outIdx;
        edge1.outIdx = edge2.outIdx;
        edge2.outIdx = firstOutIdx;
    }

    static void swapSides(ClipperEdge edge1, ClipperEdge edge2) {
        ClipperEdgeSide firstSide = edge1.side;
        edge1.side = edge2.side;
        edge2.side = firstSide;
    }

    static long topX(ClipperEdge edge, long currentY) {
        if (currentY == edge.top.y) {
            return edge.top.x;
        }
        return edge.bot.x + Math.round(edge.dx * (currentY - edge.bot.y));
    }

    public ClipperEdge() {
        this.top = new LongPoint();
        this.bot = new LongPoint();
        this.curr = new LongPoint();
    }

    public ClipperEdge findNextLocMin() {
        ClipperEdge edge = this;
        ClipperEdge horzStart;
        while (true) {
            if (!edge.bot.equals(edge.prev.bot) || edge.curr.equals(edge.top)) {
                edge = edge.next;
                continue;
            }
            if (edge.dx != -3.4E38 && edge.prev.dx != -3.4E38) return edge;
            while (edge.prev.dx == -3.4E38) {
                edge = edge.prev;
            }
            horzStart = edge;
            while (edge.dx == -3.4E38) {
                edge = edge.next;
            }
            if (edge.top.y != edge.prev.bot.y) break;
        }
        if (horzStart.prev.bot.x < edge.bot.x) {
            edge = horzStart;
        }
        return edge;
    }

    public ClipperEdge getMaximaPair() {
        if (this.next.top.equals(this.top) && this.next.nextInLML == null) {
            return this.next;
        }
        if (this.prev.top.equals(this.top) && this.prev.nextInLML == null) {
            return this.prev;
        }
        return null;
    }

     ClipperEdge getMaximaPairEx() {
        ClipperEdge result = this.getMaximaPair();
        if (result == null || result.outIdx == -2 || result.nextInAEL == result.prevInAEL && !result.isHorizontal()) {
            return null;
        }
        return result;
    }

    public ClipperEdge getNextInAEL(int direction) {
        return direction == ClipperDirection.LEFT_TO_RIGHT ? this.nextInAEL : this.prevInAEL;
    }

    public boolean isContributing(int clipFillType, int subjFillType, int clipType) {
        int fillType;
        if (this.polyType == ClipperPolyType.SUBJECT) {
            fillType = subjFillType;
        } else {
            fillType = clipFillType;
            clipFillType = subjFillType;
        }
        switch (fillType) {
            case ClipperPolyFillType.EVEN_ODD:
                if (this.windDelta != 0 || this.windCnt == 1) break;
                return false;
            case ClipperPolyFillType.NON_ZERO:
                if (Math.abs(this.windCnt) == 1) break;
                return false;
            case ClipperPolyFillType.POSITIVE:
                if (this.windCnt == 1) break;
                return false;
            default:
                if (this.windCnt == -1) break;
                return false;
        }
        switch (clipType) {
            case ClipperJoinType.INTERSECTION:
                switch (clipFillType) {
                    case ClipperPolyFillType.EVEN_ODD: 
                    case ClipperPolyFillType.NON_ZERO:
                        return this.windCnt2 != 0;
                    case ClipperPolyFillType.POSITIVE:
                        return this.windCnt2 > 0;
                }
                return this.windCnt2 < 0;
            case ClipperJoinType.UNION:
                switch (clipFillType) {
                    case ClipperPolyFillType.EVEN_ODD: 
                    case ClipperPolyFillType.NON_ZERO:
                        return this.windCnt2 == 0;
                    case ClipperPolyFillType.POSITIVE:
                        return this.windCnt2 <= 0;
                }
                return this.windCnt2 >= 0;
            case ClipperJoinType.DIFFERENCE:
                if (this.polyType == ClipperPolyType.SUBJECT) {
                    switch (clipFillType) {
                        case ClipperPolyFillType.EVEN_ODD: 
                        case ClipperPolyFillType.NON_ZERO:
                            return this.windCnt2 == 0;
                        case ClipperPolyFillType.POSITIVE:
                            return this.windCnt2 <= 0;
                    }
                    return this.windCnt2 >= 0;
                }
                switch (clipFillType) {
                    case ClipperPolyFillType.EVEN_ODD: 
                    case ClipperPolyFillType.NON_ZERO:
                        return this.windCnt2 != 0;
                    case ClipperPolyFillType.POSITIVE:
                        return this.windCnt2 > 0;
                }
                return this.windCnt2 < 0;
            case ClipperJoinType.XOR:
                if (this.windDelta == 0) {
                    switch (clipFillType) {
                        case ClipperPolyFillType.EVEN_ODD: 
                        case ClipperPolyFillType.NON_ZERO:
                            return this.windCnt2 == 0;
                        case ClipperPolyFillType.POSITIVE:
                            return this.windCnt2 <= 0;
                    }
                    return this.windCnt2 >= 0;
                }
                return true;
        }
        return true;
    }

    public boolean isEvenOddFillType(int subjFillType, int clipFillType) {
        if (this.polyType == ClipperPolyType.SUBJECT) {
            return subjFillType == ClipperPolyFillType.EVEN_ODD;
        }
        return clipFillType == ClipperPolyFillType.EVEN_ODD;
    }

    public boolean isEvenOddAltFillType(int subjFillType, int clipFillType) {
        if (this.polyType == ClipperPolyType.SUBJECT) {
            return clipFillType == ClipperPolyFillType.EVEN_ODD;
        }
        return subjFillType == ClipperPolyFillType.EVEN_ODD;
    }

    public boolean isHorizontal() {
        return this.delta.y == 0L;
    }

    public boolean isIntermediate(double y) {
        return this.top.y == y && this.nextInLML != null;
    }

    public void reverseHorizontal() {
        long topValue = this.top.x;
        this.top.x = this.bot.x;
        this.bot.x = topValue;
        LongPoint point = this.top;
        topValue = point.z;
        point = this.bot;
        long botValue = point.z;
        this.top.z = botValue;
        botValue = topValue;
        this.bot.z = botValue;
    }

    public void setBot(LongPoint point) {
        this.bot.set(point);
    }

    public void setCurr(LongPoint point) {
        this.curr.set(point);
    }

    public void setTop(LongPoint point) {
        this.top.set(point);
    }

    public String toString() {
        return "TEdge [Bot=" + this.bot + ", Curr=" + this.curr + ", Top=" + this.top + ", Delta=" + this.delta + ", Dx=" + this.dx + ", PolyTyp=" + this.polyType + ", Side=" + this.side + ", WindDelta=" + this.windDelta + ", WindCnt=" + this.windCnt + ", WindCnt2=" + this.windCnt2 + ", OutIdx=" + this.outIdx + ", Next=" + this.next + ", Prev=" + this.prev + ", NextInLML=" + this.nextInLML + ", NextInAEL=" + this.nextInAEL + ", PrevInAEL=" + this.prevInAEL + ", NextInSEL=" + this.nextInSEL + ", PrevInSEL=" + this.prevInSEL + "]";
    }
}

