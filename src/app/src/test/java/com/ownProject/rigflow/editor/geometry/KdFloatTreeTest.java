package com.ownProject.rigflow.editor.geometry;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.test.Test;

import java.util.Random;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The kd-tree axis comparators were recovered as bridge methods calling themselves with float casts
 * (ClassCastException on the first sort), and the split used the other axis's ordering.
 */
public class KdFloatTreeTest {
    @Test
    public void nearestMatchesBruteForce() {
        Random random = new Random(42);
        Array points = new Array();
        float[][] xy = new float[300][2];
        for (int i = 0; i < xy.length; i++) {
            xy[i][0] = random.nextFloat() * 1000 - 500;
            xy[i][1] = random.nextFloat() * 1000 - 500;
            points.add(new KdFloatTreePoint(xy[i][0], xy[i][1], i));
        }
        KdFloatTree tree = KdFloatTree.build(points);
        KdFloatTreeResult result = new KdFloatTreeResult();
        for (int q = 0; q < 500; q++) {
            float x = random.nextFloat() * 1200 - 600, y = random.nextFloat() * 1200 - 600;
            int best = -1;
            float bestDistance = Float.MAX_VALUE;
            for (int i = 0; i < xy.length; i++) {
                float dx = xy[i][0] - x, dy = xy[i][1] - y, d = dx * dx + dy * dy;
                if (d < bestDistance) {
                    bestDistance = d;
                    best = i;
                }
            }
            tree.findNearest(x, y, result);
            assertEquals("nearest point to (" + x + ", " + y + ")", best, (int)result.value);
        }
    }

    @Test
    public void singlePoint() {
        Array points = new Array();
        points.add(new KdFloatTreePoint(3, 4, 7));
        KdFloatTreeResult result = new KdFloatTreeResult();
        KdFloatTree.build(points).findNearest(0, 0, result);
        assertEquals("value", 7, (int)result.value);
        assertTrue("distance squared " + result.distanceSquared, Math.abs(result.distanceSquared - 25.0f) < 1e-5f);
    }
}
