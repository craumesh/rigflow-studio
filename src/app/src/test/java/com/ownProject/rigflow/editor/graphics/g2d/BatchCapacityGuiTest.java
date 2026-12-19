package com.ownProject.rigflow.editor.graphics.g2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.BufferUtils;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;

import java.nio.ByteBuffer;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that a polygon with more vertices (or more triangle indices) than the batch's
 * capacity made TwoColorPolygonBatch.draw(Texture, float[], int, int, short[], int, int) throw an
 * ArrayIndexOutOfBoundsException (it flushed, but did not check the capacity again before it copied the polygon in). Such
 * a polygon is now drawn in parts (drawSplit).
 * <p>
 * Each test draws with a batch for 100 vertices (600 vertex floats, 600 triangle indices) into an 80x80 frame buffer. The
 * polygons cover a grid of 8x8 pixel cells; each cell is made of triangles, and four probe pixels per cell (two inside
 * each half of each diagonal) must be painted, so a triangle that is dropped shows. Pixels outside the polygons must stay
 * unpainted.
 */
public class BatchCapacityGuiTest {
    private static final int CAPACITY = 100;
    private static final int SIZE = 80;
    private static final int CELL = 8;
    /** Red channel of a fully covered probe pixel drawn with alpha 1, and with alpha 0.5 covered by two triangles. */
    private static final int OPAQUE_MIN = 250, OPAQUE_MAX = 255, HALF_TWICE_MIN = 165, HALF_TWICE_MAX = 215;

    /** A polygon in the batch's vertex format (x, y, light, dark, u, v) that covers a grid of cells. */
    private static final class Polygon {
        final String name;
        final int x, y, cols, rows;
        final float[] vertices;
        final short[] triangles;
        final int redMin, redMax;

        private Polygon(String name, int x, int y, int cols, int rows, float[] vertices, short[] triangles, int redMin, int redMax) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.cols = cols;
            this.rows = rows;
            this.vertices = vertices;
            this.triangles = triangles;
            this.redMin = redMin;
            this.redMax = redMax;
        }

        private static void vertex(float[] vertices, int index, float x, float y, float light) {
            int i = index * 6;
            vertices[i] = x;
            vertices[i + 1] = y;
            vertices[i + 2] = light;
            vertices[i + 3] = 0; // dark
            vertices[i + 4] = 0.5f;
            vertices[i + 5] = 0.5f;
        }

        /** Every cell has its own 4 vertices and 2 triangles (a, b, c and c, d, a), drawn opaque. */
        static Polygon separateQuads(String name, int x, int y, int cols, int rows) {
            int cells = cols * rows;
            float[] vertices = new float[cells * 4 * 6];
            short[] triangles = new short[cells * 6];
            float light = Color.WHITE.toFloatBits();
            for (int cell = 0; cell < cells; cell++) {
                float x0 = x + (cell % cols) * CELL, y0 = y + (cell / cols) * CELL;
                vertex(vertices, cell * 4, x0, y0, light);
                vertex(vertices, cell * 4 + 1, x0, y0 + CELL, light);
                vertex(vertices, cell * 4 + 2, x0 + CELL, y0 + CELL, light);
                vertex(vertices, cell * 4 + 3, x0 + CELL, y0, light);
                int a = cell * 4, t = cell * 6;
                triangles[t] = (short)a;
                triangles[t + 1] = (short)(a + 1);
                triangles[t + 2] = (short)(a + 2);
                triangles[t + 3] = (short)(a + 2);
                triangles[t + 4] = (short)(a + 3);
                triangles[t + 5] = (short)a;
            }
            return new Polygon(name, x, y, cols, rows, vertices, triangles, OPAQUE_MIN, OPAQUE_MAX);
        }

        /**
         * One vertex per grid corner, shared by the neighbouring cells, and 4 triangles per cell: both ways of cutting the
         * cell along a diagonal (a, b, c; c, d, a; b, c, d; d, a, b). Alpha 0.5, so a probe pixel, which two triangles
         * cover, is painted to about 0.75 and to about 0.5 when one of them is missing.
         */
        static Polygon sharedVertices(String name, int x, int y, int cols, int rows) {
            int columns = cols + 1;
            float[] vertices = new float[columns * (rows + 1) * 6];
            short[] triangles = new short[cols * rows * 12];
            float light = new Color(1, 1, 1, 0.5f).toFloatBits();
            for (int r = 0; r <= rows; r++) {
                for (int c = 0; c <= cols; c++) vertex(vertices, r * columns + c, x + c * CELL, y + r * CELL, light);
            }
            int t = 0;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    short a = (short)(r * columns + c), b = (short)(a + columns), cc = (short)(b + 1), d = (short)(a + 1);
                    short[] cell = {a, b, cc, cc, d, a, b, cc, d, d, a, b};
                    for (short index : cell) triangles[t++] = index;
                }
            }
            return new Polygon(name, x, y, cols, rows, vertices, triangles, HALF_TWICE_MIN, HALF_TWICE_MAX);
        }
    }

    private interface Drawing {
        void draw(TwoColorPolygonBatch batch, Texture texture, Texture otherTexture);
    }

    private static Texture whiteTexture() {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    private static void draw(TwoColorPolygonBatch batch, Texture texture, Polygon polygon) {
        batch.draw(texture, polygon.vertices, 0, polygon.vertices.length, polygon.triangles, 0, polygon.triangles.length);
    }

    /**
     * Runs the drawing with a CAPACITY-vertex batch into a cleared SIZE x SIZE frame buffer on the render thread, reads the
     * frame buffer back and checks the polygons' cells. Returns what is wrong, or null.
     */
    private static String run(Drawing drawing, Polygon... polygons) {
        GuiApp.startEditing();
        String result = GuiApp.ui(() -> {
            Texture texture = whiteTexture(), otherTexture = whiteTexture();
            TwoColorPolygonBatch batch = new TwoColorPolygonBatch(CAPACITY);
            FrameBuffer frameBuffer = new FrameBuffer(Pixmap.Format.RGBA8888, SIZE, SIZE, false);
            boolean inFrameBuffer = false;
            try {
                frameBuffer.begin();
                inFrameBuffer = true;
                Gdx.gl.glClearColor(0, 0, 0, 0);
                Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, SIZE, SIZE));
                boolean batchBegun = false;
                try {
                    batch.begin();
                    batchBegun = true;
                    try {
                        drawing.draw(batch, texture, otherTexture);
                    } catch (Throwable t) {
                        Gdx.gl.glDepthMask(true); // begin() set it off
                        return "drawing threw " + t + (t.getStackTrace().length > 0 ? " at " + t.getStackTrace()[0] : "");
                    }
                    batch.end();
                    batchBegun = false;
                    ByteBuffer pixels = BufferUtils.newByteBuffer(SIZE * SIZE * 4);
                    Gdx.gl.glReadPixels(0, 0, SIZE, SIZE, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, pixels);
                    return check(pixels, polygons);
                } finally {
                    if (batchBegun) batch.end();
                }
            } finally {
                if (inFrameBuffer) frameBuffer.end();
                batch.dispose();
                frameBuffer.dispose();
                texture.dispose();
                otherTexture.dispose();
            }
        });
        GuiApp.settle();
        GuiApp.checkErrors();
        return result;
    }

    private static int red(ByteBuffer pixels, int x, int y) {
        return pixels.get((y * SIZE + x) * 4) & 0xFF;
    }

    private static String check(ByteBuffer pixels, Polygon[] polygons) {
        StringBuilder wrong = new StringBuilder();
        int wrongCount = 0;
        for (Polygon polygon : polygons) {
            for (int cell = 0; cell < polygon.cols * polygon.rows; cell++) {
                int cx = polygon.x + (cell % polygon.cols) * CELL, cy = polygon.y + (cell / polygon.cols) * CELL;
                int[][] probes = {{CELL / 4, CELL / 2}, {CELL * 3 / 4, CELL / 2}, {CELL / 2, CELL / 4}, {CELL / 2, CELL * 3 / 4}};
                for (int[] probe : probes) {
                    int value = red(pixels, cx + probe[0], cy + probe[1]);
                    if (value >= polygon.redMin && value <= polygon.redMax) continue;
                    if (wrongCount++ < 8) {
                        wrong.append("\n  ").append(polygon.name).append(" cell (").append(cell % polygon.cols).append(',').append(cell / polygon.cols)
                                .append(") pixel (").append(cx + probe[0]).append(',').append(cy + probe[1]).append(") red ").append(value)
                                .append(", expected ").append(polygon.redMin).append("..").append(polygon.redMax);
                    }
                }
            }
        }
        int spill = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean inside = false;
                for (Polygon polygon : polygons)
                    if (x >= polygon.x && x < polygon.x + polygon.cols * CELL && y >= polygon.y && y < polygon.y + polygon.rows * CELL) inside = true;
                if (!inside && red(pixels, x, y) != 0) spill++;
            }
        }
        if (wrongCount == 0 && spill == 0) return null;
        return (wrongCount > 0 ? wrongCount + " probe pixels of the polygons are wrong (first 8):" + wrong : "")
                + (spill > 0 ? "\n  " + spill + " pixels outside the polygons are painted" : "");
    }

    /** A polygon of 160 vertices (more than the batch's 100; 80 triangles fit) is drawn completely. */
    @Test(timeout = 180000)
    public void aPolygonWithMoreVerticesThanTheBatchHoldsIsDrawnCompletely() {
        Polygon polygon = Polygon.separateQuads("large", 0, 0, 10, 4);
        assertTrue("the polygon has more vertices than the batch", polygon.vertices.length > CAPACITY * 6);
        assertTrue("the polygon's triangles fit in the batch", polygon.triangles.length <= CAPACITY * 2 * 3);
        assertNull("polygon with more vertices than the batch", run((batch, texture, other) -> draw(batch, texture, polygon), polygon));
    }

    /** A polygon of 100 shared vertices (fits) with 324 triangles (more than the batch's 200) is drawn completely. */
    @Test(timeout = 180000)
    public void aPolygonWithMoreTrianglesThanTheBatchHoldsIsDrawnCompletely() {
        Polygon polygon = Polygon.sharedVertices("shared", 0, 0, 9, 9);
        assertTrue("the polygon's vertices fit in the batch", polygon.vertices.length <= CAPACITY * 6);
        assertTrue("the polygon has more triangles than the batch", polygon.triangles.length > CAPACITY * 2 * 3);
        assertNull("polygon with more triangle indices than the batch", run((batch, texture, other) -> draw(batch, texture, polygon), polygon));
    }

    /** A small polygon waits in the batch (same texture); the large polygon drawn after it is complete, and so is the small one. */
    @Test(timeout = 180000)
    public void aLargePolygonDrawnAfterASmallOneWithTheSameTextureIsDrawnCompletely() {
        Polygon small = Polygon.separateQuads("small", 0, 40, 3, 1);
        Polygon large = Polygon.separateQuads("large", 0, 0, 10, 4);
        assertNull("small, then large polygon, same texture", run((batch, texture, other) -> {
            draw(batch, texture, small);
            draw(batch, texture, large);
        }, small, large));
    }

    /** A small polygon is drawn with another texture; the large polygon drawn right after the texture switch is complete, and so is the small one. */
    @Test(timeout = 180000)
    public void aLargePolygonDrawnRightAfterATextureSwitchIsDrawnCompletely() {
        Polygon small = Polygon.separateQuads("small", 0, 40, 3, 1);
        Polygon large = Polygon.separateQuads("large", 0, 0, 10, 4);
        assertNull("small polygon with another texture, then large polygon", run((batch, texture, other) -> {
            draw(batch, other, small);
            draw(batch, texture, large);
        }, small, large));
    }
}
