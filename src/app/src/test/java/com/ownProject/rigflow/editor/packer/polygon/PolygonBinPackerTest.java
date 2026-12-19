package com.ownProject.rigflow.editor.packer.polygon;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.packer.ProgressTracker;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/** The recovered packPage() assigned the best page only when two candidates existed, so it returned null. */
public class PolygonBinPackerTest {
    private static PackerPolygon square(String name, float size) {
        return new PackerPolygon(new FloatArray(new float[]{0, 0, size, 0, size, size, 0, size}), 0, 0, 0, name, null);
    }

    @Test(timeout = 60000)
    public void packsSquaresIntoAPage() {
        RigflowPackerSettings settings = new RigflowPackerSettings();
        PolygonBinPacker packer = new PolygonBinPacker(settings);
        packer.progressTracker = new ProgressTracker() {
            @Override
            public void progress(float progress) {
            }
        };
        Array polygons = new Array();
        polygons.add(square("a", 32));
        polygons.add(square("b", 24));
        polygons.add(square("c", 16));
        PolygonBinPackerPage page = packer.packPage(false, 128, 128, 2, polygons);
        assertNotNull("a page is returned", page);
        assertEquals("all placed", 3, page.placedPolygons.size);
        assertEquals("none left", 0, page.unplacedPolygons.size);
        int n = page.placedPolygons.size;
        float[] minX = new float[n], minY = new float[n], maxX = new float[n], maxY = new float[n];
        float tol = 1e-3f;
        for (int i = 0; i < n; i++) {
            PackerPolygon p = (PackerPolygon)page.placedPolygons.get(i);
            assertTrue("placed polygon " + p.name + " has vertices", p.vertices.size >= 2 && p.vertices.size % 2 == 0);
            float x0 = Float.POSITIVE_INFINITY, y0 = Float.POSITIVE_INFINITY;
            float x1 = Float.NEGATIVE_INFINITY, y1 = Float.NEGATIVE_INFINITY;
            for (int v = 0; v < p.vertices.size; v += 2) {
                float vx = p.x + p.vertices.get(v);
                float vy = p.y + p.vertices.get(v + 1);
                if (vx < x0) x0 = vx;
                if (vy < y0) y0 = vy;
                if (vx > x1) x1 = vx;
                if (vy > y1) y1 = vy;
            }
            assertTrue(p.name + " fits inside page bounds: [" + x0 + "," + y0 + "]..[" + x1 + "," + y1 + "]",
                    x0 >= -tol && y0 >= -tol && x1 <= 128 + tol && y1 <= 128 + tol);
            minX[i] = x0;
            minY[i] = y0;
            maxX[i] = x1;
            maxY[i] = y1;
        }
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                boolean disjoint = maxX[i] <= minX[j] + tol || maxX[j] <= minX[i] + tol
                        || maxY[i] <= minY[j] + tol || maxY[j] <= minY[i] + tol;
                assertTrue("placed polygons " + ((PackerPolygon)page.placedPolygons.get(i)).name + " and "
                        + ((PackerPolygon)page.placedPolygons.get(j)).name + " do not overlap", disjoint);
            }
        }
    }
}
