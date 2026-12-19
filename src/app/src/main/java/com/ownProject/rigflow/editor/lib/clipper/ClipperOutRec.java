package com.ownProject.rigflow.editor.lib.clipper;

final class ClipperOutRec {
    int index;
    boolean isHole;
    boolean isOpen;
    ClipperOutRec firstLeft;
    ClipperOutPt points;
    ClipperOutPt bottomPoint;
    ClipperPolyNode polyNode;

    public double area() {
        return this.points.area();
    }

    public static ClipperOutRec parseFirstLeft(ClipperOutRec outRec) {
        while (outRec != null) {
            ClipperOutRec current = outRec;
            if (current.points != null) break;
            outRec = outRec.firstLeft;
        }
        return outRec;
    }
}

