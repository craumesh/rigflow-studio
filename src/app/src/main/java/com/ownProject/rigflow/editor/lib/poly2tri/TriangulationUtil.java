package com.ownProject.rigflow.editor.lib.poly2tri;

public final class TriangulationUtil {
    public static boolean smartIncircle(DelaunayPoint pa, DelaunayPoint pb, DelaunayPoint pc, DelaunayPoint pd) {
        double pdx = pd.getX();
        double pdy = pd.getY();
        double adx = pa.getX() - pdx;
        double ady = pa.getY() - pdy;
        double bdx = pb.getX() - pdx;
        double bdy = pb.getY() - pdy;
        double adxBdy = adx * bdy;
        double bdxAdy = bdx * ady;
        double oabd = adxBdy - bdxAdy;
        if (oabd <= 0.0) {
            return false;
        }
        double cdx = pc.getX() - pdx;
        double cdy = pc.getY() - pdy;
        double cdxAdy = cdx * ady;
        double adxCdy = adx * cdy;
        double ocad = cdxAdy - adxCdy;
        if (ocad <= 0.0) {
            return false;
        }
        double bdxCdy = bdx * cdy;
        double cdxBdy = cdx * bdy;
        double aLift = adx * adx + ady * ady;
        double bLift = bdx * bdx + bdy * bdy;
        double cLift = cdx * cdx + cdy * cdy;
        double det = aLift * (bdxCdy - cdxBdy) + bLift * ocad + cLift * oabd;
        return det > 0.0;
    }

    public static boolean inScanArea(DelaunayPoint pa, DelaunayPoint pb, DelaunayPoint pc, DelaunayPoint pd) {
        double pdx = pd.getX();
        double pdy = pd.getY();
        double adx = pa.getX() - pdx;
        double ady = pa.getY() - pdy;
        double bdx = pb.getX() - pdx;
        double bdy = pb.getY() - pdy;
        double adxBdy = adx * bdy;
        double bdxAdy = bdx * ady;
        double oabd = adxBdy - bdxAdy;
        if (oabd <= 0.0) {
            return false;
        }
        double cdx = pc.getX() - pdx;
        double cdy = pc.getY() - pdy;
        double cdxAdy = cdx * ady;
        double adxCdy = adx * cdy;
        double ocad = cdxAdy - adxCdy;
        return !(ocad <= 0.0);
    }

    public static TriangleOrientation orient2d(DelaunayPoint pa, DelaunayPoint pb, DelaunayPoint pc) {
        double detLeft = (pa.getX() - pc.getX()) * (pb.getY() - pc.getY());
        double detRight = (pa.getY() - pc.getY()) * (pb.getX() - pc.getX());
        double det = detLeft - detRight;
        if (det > -1.0E-12 && det < 1.0E-12) {
            return TriangleOrientation.Collinear;
        }
        if (det > 0.0) {
            return TriangleOrientation.CCW;
        }
        return TriangleOrientation.CW;
    }
}

