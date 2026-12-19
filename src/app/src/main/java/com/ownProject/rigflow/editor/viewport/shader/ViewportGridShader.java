package com.ownProject.rigflow.editor.viewport.shader;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.viewport.LineRenderer;

/**
 * Analytic GPU GLSL adaptive viewport grid and origin reticle shader.
 * Renders multi-scale crisp grid overlays (lines, squares, dots) and cool-slate origin axes
 * in a single fullscreen quad pass without ShapeRenderer vertex churn.
 */
public final class ViewportGridShader {
    public static final int GRID_NONE = 0;
    public static final int GRID_LINES = 1;
    public static final int GRID_SQUARES = 2;
    public static final int GRID_DOTS = 3;

    public static final String VERTEX_SHADER = """
            attribute vec4 a_position;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec2 v_screenPos;
            varying vec2 v_texCoords;
            void main() {
                v_screenPos = a_position.xy;
                v_texCoords = a_texCoord0;
                gl_Position = u_projTrans * a_position;
            }
            """;

    public static final String FRAGMENT_SHADER = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            uniform sampler2D u_texture;
            uniform vec2 u_origin;
            uniform float u_gridStep;
            uniform float u_gridType;
            uniform vec4 u_gridColor;
            uniform float u_drawAxes;
            uniform float u_alpha;
            varying vec2 v_screenPos;
            varying vec2 v_texCoords;

            void main() {
                float texAlpha = texture2D(u_texture, v_texCoords).a;
                vec2 p = v_screenPos - u_origin;

                vec3 outRgb = vec3(0.0);
                float outA = 0.0;

                if (u_gridType > 0.5 && u_gridColor.a > 0.001) {
                    float stepPx = max(u_gridStep, 8.0);
                    float majorStep = stepPx * 4.0;
                    vec2 minorDist = abs(mod(p + stepPx * 0.5, stepPx) - stepPx * 0.5);
                    vec2 majorDist = abs(mod(p + majorStep * 0.5, majorStep) - majorStep * 0.5);
                    float minorFade = smoothstep(8.0, 16.0, stepPx);

                    float gridMask = 0.0;
                    if (u_gridType < 1.5) {
                        float minorLine = 1.0 - smoothstep(0.35, 1.05, min(minorDist.x, minorDist.y));
                        float majorLine = 1.0 - smoothstep(0.40, 1.15, min(majorDist.x, majorDist.y));
                        gridMask = max(minorLine * 0.55 * minorFade, majorLine);
                    } else if (u_gridType < 2.5) {
                        float sqMinor = 1.0 - smoothstep(1.2, 2.0, max(minorDist.x, minorDist.y));
                        float sqMajor = 1.0 - smoothstep(1.5, 2.3, max(majorDist.x, majorDist.y));
                        gridMask = max(sqMinor * 0.72 * minorFade, sqMajor);
                    } else {
                        float dotMinor = 1.0 - smoothstep(0.85, 1.65, length(minorDist));
                        float dotMajor = 1.0 - smoothstep(1.15, 2.05, length(majorDist));
                        gridMask = max(dotMinor * 0.72 * minorFade, dotMajor);
                    }

                    outRgb = u_gridColor.rgb;
                    outA = u_gridColor.a * u_alpha * gridMask;
                }

                if (u_drawAxes > 0.5) {
                    float xMask = 1.0 - smoothstep(0.45, 1.25, abs(p.y));
                    float yMask = 1.0 - smoothstep(0.45, 1.25, abs(p.x));
                    float diam = abs((abs(p.x) + abs(p.y)) - 4.5);
                    float retMask = 1.0 - smoothstep(0.45, 1.25, diam);

                    vec3 xCol = vec3(0.24, 0.34, 0.42);
                    vec3 yCol = vec3(0.26, 0.30, 0.44);
                    vec3 retCol = vec3(0.34, 0.46, 0.56);

                    float axisA = max(max(xMask, yMask), retMask) * 0.88 * u_alpha;
                    if (axisA > 0.001) {
                        vec3 axisRgb = yCol;
                        if (xMask >= yMask) axisRgb = xCol;
                        if (retMask >= max(xMask, yMask)) axisRgb = retCol;
                        float totalA = axisA + outA * (1.0 - axisA);
                        outRgb = totalA > 0.0001
                                ? (axisRgb * axisA + outRgb * outA * (1.0 - axisA)) / totalA
                                : axisRgb;
                        outA = totalA;
                    }
                }

                outA *= texAlpha;
                if (outA < 0.002) discard;
                gl_FragColor = vec4(outRgb, outA);
            }
            """;

    private ShaderProgram program;
    private Texture unitTexture;
    private boolean available;
    private final Matrix4 savedProj = new Matrix4();
    private final Matrix4 savedTransform = new Matrix4();

    public ViewportGridShader() {
        try {
            ShaderProgram compiled = new ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER);
            if (!compiled.isCompiled()) {
                EditorGlobals.logError("Unable to compile ViewportGridShader: " + compiled.getLog(), new RuntimeException());
                compiled.dispose();
                this.available = false;
                return;
            }
            Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            pixmap.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            pixmap.fill();
            Texture tex = new Texture(pixmap);
            tex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
            pixmap.dispose();
            this.program = compiled;
            this.unitTexture = tex;
            this.available = true;
        } catch (Throwable ex) {
            EditorGlobals.logError("Failed to initialize ViewportGridShader", ex);
            dispose();
        }
    }

    public boolean isAvailable() {
        return this.available && this.program != null && this.unitTexture != null;
    }

    public void render(
            LineRenderer batch,
            float viewWidth,
            float viewHeight,
            float originX,
            float originY,
            int gridType,
            float gridStepPx,
            Color gridColor,
            boolean drawAxes,
            float alpha) {
        if (!isAvailable() || batch == null || viewWidth <= 0.0f || viewHeight <= 0.0f) {
            return;
        }
        this.savedProj.set(batch.getProjectionMatrix());
        this.savedTransform.set(batch.getTransformMatrix());
        boolean wasBlendEnabled = Gdx.gl.glIsEnabled(GL20.GL_BLEND);

        try {
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

            batch.getTransformMatrix().idt();
            batch.getProjectionMatrix().setToOrtho2D(0.0f, 0.0f, viewWidth, viewHeight);
            batch.setShader(this.program);
            batch.begin();
            this.program.setUniformf("u_origin", originX, originY);
            this.program.setUniformf("u_gridStep", Math.max(gridStepPx, 8.0f));
            this.program.setUniformf("u_gridType", (float) gridType);
            if (gridColor != null) {
                this.program.setUniformf("u_gridColor", gridColor.r, gridColor.g, gridColor.b, gridColor.a);
            } else {
                this.program.setUniformf("u_gridColor", 0.0f, 0.0f, 0.0f, 0.0f);
            }
            this.program.setUniformf("u_drawAxes", drawAxes ? 1.0f : 0.0f);
            this.program.setUniformf("u_alpha", alpha);
            batch.setColor(Color.WHITE);
            batch.draw(this.unitTexture, 0.0f, 0.0f, viewWidth, viewHeight, 0, 0, 1, 1, false, false);
            batch.end();
        } finally {
            batch.setShader(null);
            batch.setProjectionMatrix(this.savedProj);
            batch.setTransformMatrix(this.savedTransform);
            if (!wasBlendEnabled) {
                Gdx.gl.glDisable(GL20.GL_BLEND);
            }
        }
    }

    public void dispose() {
        this.available = false;
        if (this.program != null) {
            this.program.dispose();
            this.program = null;
        }
        if (this.unitTexture != null) {
            this.unitTexture.dispose();
            this.unitTexture = null;
        }
    }
}
