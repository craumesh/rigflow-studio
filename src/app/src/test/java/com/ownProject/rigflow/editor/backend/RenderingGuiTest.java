package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.BufferUtils;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;

import java.nio.ByteBuffer;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The editor's own GL20/GL30 backend (LwjglGL20 + Lwjgl3GL32 fallback) in the real context: frame buffers,
 * texture upload, SpriteBatch, and index-buffer draws with a partial count.
 */
public class RenderingGuiTest {
    private static final int SIZE = 32;

    private static int pixel(int x, int y) {
        ByteBuffer p = BufferUtils.newByteBuffer(4);
        Gdx.gl.glReadPixels(x, y, 1, 1, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, p);
        return (p.get(0) & 0xFF) << 24 | (p.get(1) & 0xFF) << 16 | (p.get(2) & 0xFF) << 8 | (p.get(3) & 0xFF);
    }

    private static String hex(int rgba) {
        return String.format("%08x", rgba);
    }

    @Test(timeout = 180000)
    public void frameBufferClearAndReadBack() {
        GuiApp.start();
        int color = GuiApp.ui(() -> {
            FrameBuffer fb = new FrameBuffer(Pixmap.Format.RGBA8888, SIZE, SIZE, false);
            try {
                fb.begin();
                Gdx.gl.glClearColor(1, 0, 0, 1);
                Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                int c = pixel(5, 5);
                fb.end();
                return c;
            } finally {
                fb.dispose();
            }
        });
        assertEquals("red read back", "ff0000ff", hex(color));
    }

    @Test(timeout = 180000)
    public void spriteBatchDrawsATexture() {
        GuiApp.start();
        int color = GuiApp.ui(() -> {
            Pixmap pm = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
            pm.setColor(Color.BLUE);
            pm.fill();
            Texture texture = new Texture(pm);
            FrameBuffer fb = new FrameBuffer(Pixmap.Format.RGBA8888, SIZE, SIZE, false);
            SpriteBatch batch = new SpriteBatch();
            try {
                fb.begin();
                Gdx.gl.glClearColor(0, 0, 0, 1);
                Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, SIZE, SIZE));
                batch.begin();
                batch.draw(texture, 0, 0, SIZE, SIZE);
                batch.end();
                int c = pixel(SIZE / 2, SIZE / 2);
                fb.end();
                return c;
            } finally {
                batch.dispose();
                fb.dispose();
                texture.dispose();
                pm.dispose();
            }
        });
        assertEquals("texture drawn", "0000ffff", hex(color));
    }

    @Test(timeout = 180000)
    public void indexBufferDrawHonoursCount() {
        GuiApp.start();
        int[] colors = GuiApp.ui(() -> {
            ShaderProgram shader = new ShaderProgram(
                    "attribute vec4 a_position; void main() { gl_Position = a_position; }",
                    "#ifdef GL_ES\nprecision mediump float;\n#endif\nvoid main() { gl_FragColor = vec4(0.0, 1.0, 0.0, 1.0); }");
            assertTrue("shader compiled: " + shader.getLog(), shader.isCompiled());
            // A full-screen quad as two triangles; drawing count 3 must render only the lower-left triangle.
            Mesh mesh = new Mesh(Mesh.VertexDataType.VertexArray, false, 4, 6, VertexAttribute.Position());
            mesh.setVertices(new float[]{-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
            mesh.setIndices(new short[]{0, 1, 3, 1, 2, 3});
            FrameBuffer fb = new FrameBuffer(Pixmap.Format.RGBA8888, SIZE, SIZE, false);
            try {
                fb.begin();
                Gdx.gl.glClearColor(0, 0, 0, 1);
                Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                shader.bind();
                mesh.render(shader, GL20.GL_TRIANGLES, 0, 3);
                int lowerLeft = pixel(4, 4), upperRight = pixel(SIZE - 4, SIZE - 4);
                fb.end();
                return new int[]{lowerLeft, upperRight};
            } finally {
                fb.dispose();
                mesh.dispose();
                shader.dispose();
            }
        });
        assertEquals("first triangle drawn", "00ff00ff", hex(colors[0]));
        assertEquals("second triangle not drawn", "000000ff", hex(colors[1]));
    }
}
