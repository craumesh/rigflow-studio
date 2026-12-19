package com.ownProject.rigflow.editor.mesh.weights;

import com.ownProject.rigflow.test.Test;

import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The Java automatic weights solver against the earlier native solver: every captured reference problem
 * (resources/autoweights, recorded from the native solver on 32-bit Java; the test that recorded them is not in the repository) gives the same weights to float
 * precision. Plus the solver's own guarantees and its speed at the calculator's size limit (3000 vertices).
 */
public class BoundedBiharmonicWeightsTest {
    @Test
    public void matchesTheNativeSolver() throws Exception {
        List<String> names = AutoWeightsFixture.names();
        assertTrue("reference problems present", names.size() >= 8);
        for (String name : names) {
            AutoWeightsFixture f = AutoWeightsFixture.load(name);
            float[] out = new float[f.weights.length];
            assertTrue(name + " solved", BoundedBiharmonicWeights.compute(f.points, f.segments, f.pointHandles, f.vertices, f.triangles, out));
            double max = 0;
            for (int i = 0; i < out.length; i++) max = Math.max(max, Math.abs(out[i] - f.weights[i]));
            assertTrue(name + ": largest difference from the native weights " + max, max < 1.0e-5);
        }
    }

    @Test
    public void weightsAreBoundedAndSumToOne() throws Exception {
        AutoWeightsFixture f = AutoWeightsFixture.load("grid-jitter-fork");
        int handles = f.handleCount();
        float[] out = new float[f.vertices.length / 2 * handles];
        assertTrue("solved", BoundedBiharmonicWeights.compute(f.points, f.segments, f.pointHandles, f.vertices, f.triangles, out));
        for (int v = 0; v < f.vertices.length / 2; v++) {
            double sum = 0;
            for (int h = 0; h < handles; h++) {
                float w = out[v * handles + h];
                assertTrue("weight in [0, 1]: " + w, w >= 0 && w <= 1);
                sum += w;
            }
            assertTrue("vertex " + v + " sums to 1: " + sum, Math.abs(sum - 1) < 1.0e-5);
        }
    }

    @Test
    public void noVertexOnAnyHandleIsRefused() {
        AutoWeightsFixture.Grid g = new AutoWeightsFixture.Grid(4, 4, 0, 0, 10);
        float[] out = new float[25];
        assertFalse("handle away from every vertex", BoundedBiharmonicWeights.compute(new float[]{5.5f, 5.5f}, new int[0], new int[]{0},
                g.vertexArray(), g.triangleArray(), out));
    }

    @Test
    public void meshPartWithoutAHandleIsRefused() {
        // A 4x4 grid with a bone along y = 20, plus a separate triangle far away that touches no handle.
        AutoWeightsFixture.Grid g = new AutoWeightsFixture.Grid(4, 4, 0, 0, 10);
        float[] grid = g.vertexArray();
        short[] gridTriangles = g.triangleArray();
        float[] vertices = java.util.Arrays.copyOf(grid, grid.length + 6);
        int base = grid.length / 2;
        vertices[grid.length] = 100;
        vertices[grid.length + 1] = 100;
        vertices[grid.length + 2] = 110;
        vertices[grid.length + 3] = 100;
        vertices[grid.length + 4] = 100;
        vertices[grid.length + 5] = 110;
        short[] triangles = java.util.Arrays.copyOf(gridTriangles, gridTriangles.length + 3);
        triangles[gridTriangles.length] = (short)base;
        triangles[gridTriangles.length + 1] = (short)(base + 1);
        triangles[gridTriangles.length + 2] = (short)(base + 2);
        float[] points = {0, 20, 20, 20, 40, 20};
        int[] segments = {0, 1, 1, 2};
        float[] out = new float[vertices.length / 2 * 2];
        assertTrue("grid alone is solved", BoundedBiharmonicWeights.compute(points, segments, new int[0], grid, gridTriangles, new float[grid.length]));
        assertFalse("island without a handle", BoundedBiharmonicWeights.compute(points, segments, new int[0], vertices, triangles, out));
    }

    /**
     * The runner's default limit (20 s) is the same as the 20 s asserted below, so a slow solve was always cut off by the runner and the assertion
     * could not fail. The runner limit is set above the asserted time (three times as much) so that the assertion fails first, with the time it
     * took; the asserted 20 s itself is unchanged.
     */
    @Test(timeout = 60000)
    public void largeMeshIsFast() {
        // About the calculator's limit: 3000 vertices, six bones.
        AutoWeightsFixture.Grid g = new AutoWeightsFixture.Grid(74, 39, 0, 0, 10);
        float[] points = {50, 200, 200, 200, 350, 200, 500, 200, 650, 200, 350, 50, 350, 350};
        int[] segments = {0, 1, 1, 2, 2, 3, 3, 4, 2, 5, 2, 6};
        int handles = segments.length / 2;
        float[] vertices = g.vertexArray();
        float[] out = new float[vertices.length / 2 * handles];
        long start = System.nanoTime();
        assertTrue("solved", BoundedBiharmonicWeights.compute(points, segments, new int[0], vertices, g.triangleArray(), out));
        long millis = (System.nanoTime() - start) / 1000000;
        System.out.println("  " + vertices.length / 2 + " vertices, " + handles + " bones: " + millis + " ms");
        assertTrue("under 20 s (" + millis + " ms)", millis < 20000);
    }
}
