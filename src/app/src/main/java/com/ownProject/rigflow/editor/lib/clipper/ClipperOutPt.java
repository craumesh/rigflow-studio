package com.ownProject.rigflow.editor.lib.clipper;

final class ClipperOutPt {
    int idx;
    LongPoint pt;
    ClipperOutPt next;
    ClipperOutPt prev;

    public static ClipperOutRec getLowermostRec(ClipperOutRec firstRec, ClipperOutRec secondRec) {
        if (firstRec.bottomPoint == null) {
            firstRec.bottomPoint = firstRec.points.getBottomPt();
        }
        if (secondRec.bottomPoint == null) {
            secondRec.bottomPoint = secondRec.points.getBottomPt();
        }
        ClipperOutPt firstBottom = firstRec.bottomPoint;
        ClipperOutPt secondBottom = secondRec.bottomPoint;
        if (firstBottom.pt.y > secondBottom.pt.y) {
            return firstRec;
        }
        if (firstBottom.pt.y < secondBottom.pt.y) {
            return secondRec;
        }
        if (firstBottom.pt.x < secondBottom.pt.x) {
            return firstRec;
        }
        if (firstBottom.pt.x > secondBottom.pt.x) {
            return secondRec;
        }
        if (firstBottom.next == firstBottom) {
            return secondRec;
        }
        if (secondBottom.next == secondBottom) {
            return firstRec;
        }
        if (ClipperOutPt.firstIsBottomPt(firstBottom, secondBottom)) {
            return firstRec;
        }
        return secondRec;
    }

    private static boolean firstIsBottomPt(ClipperOutPt firstBottomPt, ClipperOutPt secondBottomPt) {
        ClipperOutPt neighbor = firstBottomPt.prev;
        while (neighbor.pt.equals(firstBottomPt.pt) && !neighbor.equals(firstBottomPt)) {
            neighbor = neighbor.prev;
        }
        double firstPrevDx = Math.abs(LongPoint.getDeltaX(firstBottomPt.pt, neighbor.pt));
        neighbor = firstBottomPt.next;
        while (neighbor.pt.equals(firstBottomPt.pt) && !neighbor.equals(firstBottomPt)) {
            neighbor = neighbor.next;
        }
        double firstNextDx = Math.abs(LongPoint.getDeltaX(firstBottomPt.pt, neighbor.pt));
        neighbor = secondBottomPt.prev;
        while (neighbor.pt.equals(secondBottomPt.pt) && !neighbor.equals(secondBottomPt)) {
            neighbor = neighbor.prev;
        }
        double secondPrevDx = Math.abs(LongPoint.getDeltaX(secondBottomPt.pt, neighbor.pt));
        neighbor = secondBottomPt.next;
        while (neighbor.pt.equals(secondBottomPt.pt) && neighbor.equals(secondBottomPt)) {
            neighbor = neighbor.next;
        }
        double secondNextDx = Math.abs(LongPoint.getDeltaX(secondBottomPt.pt, neighbor.pt));
        if (Math.max(firstPrevDx, firstNextDx) == Math.max(secondPrevDx, secondNextDx) && Math.min(firstPrevDx, firstNextDx) == Math.min(secondPrevDx, secondNextDx)) {
            return firstBottomPt.area() > 0.0;
        }
        return firstPrevDx >= secondPrevDx && firstPrevDx >= secondNextDx || firstNextDx >= secondPrevDx && firstNextDx >= secondNextDx;
    }

    public ClipperOutPt duplicate(boolean insertAfter) {
        ClipperOutPt result = new ClipperOutPt();
        LongPoint ptCopy = new LongPoint(this.pt);
        result.pt = ptCopy;
        result.idx = this.idx;
        if (insertAfter) {
            result.next = this.next;
            result.prev = this;
            this.next.prev = result;
            this.next = result;
        } else {
            result.prev = this.prev;
            result.next = this;
            this.prev.next = result;
            this.prev = result;
        }
        return result;
    }

    private ClipperOutPt getBottomPt() {
        ClipperOutPt dups = null;
        ClipperOutPt cursor = this.next;
        ClipperOutPt bottom = this;
        while (cursor != bottom) {
            if (cursor.pt.y > bottom.pt.y) {
                bottom = cursor;
                dups = null;
            } else if (cursor.pt.y == bottom.pt.y && cursor.pt.x <= bottom.pt.x) {
                if (cursor.pt.x < bottom.pt.x) {
                    dups = null;
                    bottom = cursor;
                } else if (cursor.next != bottom && cursor.prev != bottom) {
                    dups = cursor;
                }
            }
            cursor = cursor.next;
        }
        if (dups != null) {
            while (dups != cursor) {
                if (!ClipperOutPt.firstIsBottomPt(cursor, dups)) {
                    bottom = dups;
                }
                dups = dups.next;
                while (!dups.pt.equals(bottom.pt)) {
                    dups = dups.next;
                }
            }
        }
        return bottom;
    }

    public void reversePolyPtLinks() {
        ClipperOutPt currPt = this;
        ClipperOutPt nextPt;
        do {
            nextPt = currPt.next;
            currPt.next = currPt.prev;
            currPt.prev = nextPt;
        } while ((currPt = nextPt) != this);
    }

    double area() {
        ClipperOutPt op = this;
        double doubleArea = 0.0;
        do {
            doubleArea += (double)(op.prev.pt.x + op.pt.x) * (double)(op.prev.pt.y - op.pt.y);
        } while ((op = op.next) != this);
        return doubleArea * 0.5;
    }
}

