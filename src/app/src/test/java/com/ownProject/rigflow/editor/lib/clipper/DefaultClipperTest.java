package com.ownProject.rigflow.editor.lib.clipper;

import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Strictly simple output (option 2) splits a polygon that touches itself into separate polygons. The recovered
 * doSimplePolygons compared a point with itself and tested each polygon against itself, so it split at every vertex.
 */
public class DefaultClipperTest {
    private static ClipperPath path(long... xy) {
        ClipperPath path = new ClipperPath(xy.length / 2);
        for (int i = 0; i < xy.length; i += 2)
            path.add(new LongPoint(xy[i], xy[i + 1]));
        return path;
    }

    private static long area(ClipperPath path) {
        long twice = 0;
        for (int i = 0, n = path.size(); i < n; i++) {
            LongPoint a = (LongPoint)path.get(i), b = (LongPoint)path.get((i + 1) % n);
            twice += a.x * b.y - b.x * a.y;
        }
        return Math.abs(twice / 2);
    }

    private static ClipperPaths union(int options, ClipperPath subject) {
        DefaultClipper clipper = new DefaultClipper(options);
        clipper.addPath(subject, ClipperPolyType.SUBJECT, true);
        ClipperPaths solution = new ClipperPaths();
        assertTrue("execute", clipper.execute(ClipperJoinType.UNION, solution, ClipperPolyFillType.NON_ZERO, ClipperPolyFillType.NON_ZERO));
        return solution;
    }

    /** Two squares that meet at one corner, drawn as one outline through the shared corner. */
    private static final long[] TOUCHING_SQUARES = {0, 0, 10, 0, 10, 10, 20, 10, 20, 20, 10, 20, 10, 10, 0, 10};

    @Test
    public void strictlySimpleSplitsAtTheTouchingCorner() {
        ClipperPaths solution = union(2, path(TOUCHING_SQUARES));
        assertEquals("polygons", 2, solution.size());
        for (int i = 0; i < solution.size(); i++) {
            assertEquals("vertices of polygon " + i, 4, ((ClipperPath)solution.get(i)).size());
            assertEquals("area of polygon " + i, 100L, area((ClipperPath)solution.get(i)));
        }
    }

    @Test
    public void defaultOptionsKeepTheArea() {
        ClipperPaths solution = union(0, path(TOUCHING_SQUARES));
        long total = 0;
        for (int i = 0; i < solution.size(); i++)
            total += area((ClipperPath)solution.get(i));
        assertEquals("total area", 200L, total);
    }
}
