package org.rigflow.editor.autorig;

import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ShortArray;
import org.rigflow.editor.lib.poly2tri.ConstrainedTriangulator;
import org.rigflow.test.Test;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/** Meshes made from pictures: one outline, no triangle turned over, every opaque pixel covered, and good for the mesh editor. */
public final class SmartMeshRemesherTest {
    private static final int SIZE = 100;
    /** The tool's default, one that does not divide the pictures evenly, and the automatic one. */
    private static final int[] STEPS = { 8, 13, 0 };

    private static BufferedImage picture(Consumer<Graphics2D> shape) {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        shape.accept(g);
        g.dispose();
        return image;
    }

    /** A mesh in pixels of its picture, y down. */
    private record Mesh(float[] xy, float[] uvs, short[] triangles, int hull) {
        static Mesh of(BufferedImage image, int step) {
            SmartMeshRemesher.MeshGeometry g = SmartMeshRemesher.generateFromImage(image, 128, 1.5f, step);
            float[] xy = g.regionUvs().clone();
            for (int i = 0; i < xy.length; i++) xy[i] *= SIZE - 1;
            return new Mesh(xy, g.regionUvs(), g.triangles(), g.hullVertexCount());
        }

        double doubleArea(int a, int b, int c) {
            return ((double) this.xy[b * 2] - this.xy[a * 2]) * (this.xy[c * 2 + 1] - this.xy[a * 2 + 1])
                    - ((double) this.xy[b * 2 + 1] - this.xy[a * 2 + 1]) * (this.xy[c * 2] - this.xy[a * 2]);
        }

        boolean covers(double x, double y) {
            for (int t = 0; t < this.triangles.length; t += 3) {
                boolean inside = true;
                for (int e = 0; e < 3 && inside; e++) {
                    int a = this.triangles[t + e] * 2, b = this.triangles[t + (e + 1) % 3] * 2;
                    double ex = this.xy[b] - this.xy[a], ey = this.xy[b + 1] - this.xy[a + 1];
                    inside = (ex * (y - this.xy[a + 1]) - ey * (x - this.xy[a])) / Math.hypot(ex, ey) >= -1.0E-3;
                }
                if (inside) return true;
            }
            return false;
        }
    }

    private static void check(String shape, BufferedImage image) {
        for (int step : STEPS) check(shape + ", step " + step, image, Mesh.of(image, step));
    }

    private static void check(String what, BufferedImage image, Mesh mesh) {
        assertTrue(what + ": there are triangles", mesh.triangles().length >= 6);
        double area = 0;
        Map<Long, Integer> uses = new HashMap<>(); // how many triangles have an edge
        for (int t = 0; t < mesh.triangles().length; t += 3) {
            int a = mesh.triangles()[t], b = mesh.triangles()[t + 1], c = mesh.triangles()[t + 2];
            double twice = mesh.doubleArea(a, b, c);
            assertTrue(what + ": triangle " + t / 3 + " is turned over: " + twice, twice > 0);
            area += twice / 2;
            uses.merge(edge(a, b), 1, Integer::sum);
            uses.merge(edge(b, c), 1, Integer::sum);
            uses.merge(edge(c, a), 1, Integer::sum);
        }

        // Going around the outline vertices uses every edge that has a triangle on one side only, once.
        double outline = 0;
        for (int i = 0; i < mesh.hull(); i++) {
            int next = (i + 1) % mesh.hull();
            assertEquals(what + ": triangles at the outline from vertex " + i + " to " + next, 1, (int) uses.getOrDefault(edge(i, next), 0));
            outline += ((double) mesh.xy()[i * 2] * mesh.xy()[next * 2 + 1] - (double) mesh.xy()[next * 2] * mesh.xy()[i * 2 + 1]) / 2;
        }
        assertEquals(what + ": edges with one triangle", mesh.hull(), uses.values().stream().filter(n -> n == 1).count());
        assertTrue(what + ": an edge has more than two triangles", uses.values().stream().allMatch(n -> n <= 2));
        assertClose(what + ": area inside the outline", area, Math.abs(outline));

        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (image.getRGB(x, y) >>> 24 >= 128) assertTrue(what + ": pixel " + x + ", " + y + " is not covered", mesh.covers(x, y));
            }
        }

        // The mesh editor triangulates the same outline and vertices again.
        FloatArray uvs = new FloatArray(mesh.uvs());
        IntArray edges = new IntArray();
        for (int i = 0; i < mesh.hull(); i++) edges.addAll(i * 2, (i + 1) % mesh.hull() * 2);
        ShortArray again = new ConstrainedTriangulator().triangulate(uvs, uvs.size, mesh.hull() * 2, edges, true, SIZE - 1, SIZE - 1);
        assertTrue(what + ": the mesh editor finds triangles", again.size > 0);
        double areaAgain = 0;
        for (int t = 0; t < again.size; t += 3) areaAgain += Math.abs(mesh.doubleArea(again.get(t), again.get(t + 1), again.get(t + 2))) / 2;
        assertClose(what + ": area triangulated again", area, areaAgain);
    }

    private static long edge(int a, int b) {
        return (long) Math.min(a, b) << 32 | Math.max(a, b);
    }

    private static void assertClose(String what, double expected, double actual) {
        assertTrue(what + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= expected * 0.001);
    }

    @Test(timeout = 60000)
    public void aUStaysOpen() {
        BufferedImage image = picture(g -> {
            g.fillRect(10, 10, 25, 83);
            g.fillRect(66, 10, 25, 83);
            g.fillRect(10, 76, 81, 17);
        });
        check("U", image);
        for (int step : STEPS) {
            Mesh mesh = Mesh.of(image, step);
            for (int y = 5; y <= 60; y++) {
                for (int x = 48; x <= 52; x++) assertTrue("step " + step + ": " + x + ", " + y + " is covered", !mesh.covers(x, y));
            }
        }
    }

    @Test(timeout = 60000)
    public void twoIslandsAreOnePiece() {
        check("two islands", picture(g -> {
            g.fillRect(8, 12, 22, 30);
            g.fillOval(60, 55, 30, 34);
        }));
    }

    @Test(timeout = 60000)
    public void aRingHasOneOutline() {
        check("ring", picture(g -> {
            g.fillOval(8, 8, 84, 84);
            g.setComposite(AlphaComposite.Clear);
            g.fillOval(28, 28, 44, 44);
        }));
    }

    @Test(timeout = 60000)
    public void squaresThatTouchAtACornerAreOnePiece() {
        check("falling squares", picture(g -> {
            g.fillRect(10, 10, 40, 40);
            g.fillRect(50, 50, 40, 40);
        }));
        check("rising squares", picture(g -> {
            g.fillRect(50, 10, 40, 40);
            g.fillRect(10, 50, 40, 40);
        }));
    }

    @Test(timeout = 60000)
    public void aRoundPictureIsCovered() {
        check("circle", picture(g -> g.fillOval(6, 6, 88, 88)));
        check("small oval", picture(g -> g.fillOval(40, 30, 13, 37)));
    }
}
