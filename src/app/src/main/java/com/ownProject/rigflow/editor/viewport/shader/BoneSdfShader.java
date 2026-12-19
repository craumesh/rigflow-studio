package com.ownProject.rigflow.editor.viewport.shader;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.viewport.LineRenderer;

/**
 * Analytic GPU GLSL signed-distance-field renderer for RigFlow skeleton primitives:
 * faceted prism bones, constrained hollow bones, joint origin rings, and null crosshairs.
 * Supports single-draw-call batched rendering via per-vertex {@code a_sdfParams} attributes,
 * with automatic fallback to per-primitive uniform draws if needed.
 * Emits premultiplied RGBA compatible with GL_ONE, GL_ONE_MINUS_SRC_ALPHA.
 */
public final class BoneSdfShader {
    public static final float MODE_BONE_SOLID = 0.0f;
    public static final float MODE_BONE_CONSTRAINED = 1.0f;
    public static final float MODE_RIM = 2.0f;
    public static final float MODE_NULL_LONG = 3.0f;
    public static final float MODE_NULL_SHORT = 4.0f;

    private static final int MAX_QUADS = 2048;
    private static final int FLOATS_PER_VERTEX = 9; // x, y, colorPacked, u, v, mode, w, h, px
    private static final int FLOATS_PER_QUAD = FLOATS_PER_VERTEX * 4;

    public static final String VERTEX_SHADER = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec4 v_color;
            varying vec2 v_texCoords;
            void main() {
                v_color = a_color;
                v_color.a = a_color.a * (255.0 / 254.0);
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
            uniform float u_mode;
            uniform vec2 u_size;
            uniform float u_pixelSize;
            varying vec4 v_color;
            varying vec2 v_texCoords;

            float sdSegment(vec2 p, vec2 a, vec2 b) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float denom = max(dot(ba, ba), 0.000001);
                float h = clamp(dot(pa, ba) / denom, 0.0, 1.0);
                return length(pa - ba * h);
            }

            vec4 compositePremul(vec4 top, vec4 bottom) {
                return top + bottom * (1.0 - top.a);
            }

            void main() {
                float texAlpha = texture2D(u_texture, v_texCoords).a;
                float alpha = clamp(v_color.a, 0.0, 1.0);
                vec3 baseRgb = alpha > 0.001 ? clamp(v_color.rgb / alpha, 0.0, 1.0) : vec3(0.0);
                float pxWorld = max(u_pixelSize, 0.0001);
                float aa = max(0.85 * pxWorld, 0.0001);
                vec4 outPm = vec4(0.0);

                if (u_mode < 1.5) {
                    float w = max(u_size.x, 0.002);
                    float h = max(u_size.y, 0.002);
                    float pad = min(min(w, h) * 0.12, 2.0 * pxWorld);
                    float x0 = pad;
                    float x1 = max(x0 + 0.001, w - pad);
                    float len = x1 - x0;
                    float xs = clamp(x0 + min(len * 0.18, h * 0.65), x0 + len * 0.12, x1 - len * 0.25);
                    float hw = max(0.5 * pxWorld, h * 0.5 - pad);
                    float y0 = hw * 0.42;
                    float yt = min(hw * 0.25, max(0.75 * pxWorld, hw * 0.09));

                    float px = v_texCoords.x * w;
                    float py = (v_texCoords.y - 0.5) * h;
                    float ay = abs(py);
                    vec2 q = vec2(px, ay);

                    float d = sdSegment(q, vec2(x0, 0.0), vec2(x0, y0));
                    d = min(d, sdSegment(q, vec2(x0, y0), vec2(xs, hw)));
                    d = min(d, sdSegment(q, vec2(xs, hw), vec2(x1, yt)));
                    d = min(d, sdSegment(q, vec2(x1, yt), vec2(x1, 0.0)));

                    float profile = ay;
                    if (px >= x0 && px <= x1) {
                        if (px <= xs) {
                            float t = clamp((px - x0) / max(xs - x0, 0.0001), 0.0, 1.0);
                            profile = mix(y0, hw, t);
                        } else {
                            float t = clamp((px - xs) / max(x1 - xs, 0.0001), 0.0, 1.0);
                            profile = mix(hw, yt, t);
                        }
                    }
                    bool inside = (px >= x0 && px <= x1 && ay <= profile);
                    float sd = inside ? -d : d;

                    float strokeW = 1.2 * pxWorld;
                    float outerMask = 1.0 - smoothstep(strokeW - aa, strokeW + aa, sd);
                    float fillMask = 1.0 - smoothstep(-aa, aa, sd);

                    vec4 outerPm = vec4(vec3(0.05, 0.07, 0.10) * (0.86 * alpha * outerMask), 0.86 * alpha * outerMask);
                    vec4 fillPm;
                    if (u_mode < 0.5) {
                        float facet = py > 0.0 ? 1.12 : 0.91;
                        vec3 bodyRgb = clamp(baseRgb * facet, 0.0, 1.0);
                        float ridgeEnd = x0 + len * 0.80;
                        float ridgeMask = 1.0 - smoothstep(0.0, max(0.75 * pxWorld, hw * 0.10), ay);
                        ridgeMask *= smoothstep(x0, xs, px) * (1.0 - smoothstep(ridgeEnd - len * 0.12, ridgeEnd, px));
                        bodyRgb = mix(bodyRgb, mix(bodyRgb, vec3(1.0), 0.42), ridgeMask * 0.65);
                        fillPm = vec4(bodyRgb * (alpha * fillMask), alpha * fillMask);
                    } else {
                        float frameW = clamp(hw * 0.34, 1.5 * pxWorld, 4.0 * pxWorld);
                        float innerMask = 1.0 - smoothstep(-frameW - aa, -frameW + aa, sd);
                        float bandMask = clamp(fillMask - innerMask, 0.0, 1.0);
                        float innerEdge = (1.0 - smoothstep(-frameW - 1.0 * pxWorld, -frameW + 0.5 * pxWorld, sd)) * innerMask;
                        vec4 hollowBg = vec4(baseRgb * (0.16 * alpha * innerMask), 0.16 * alpha * innerMask);
                        vec4 bandPm = vec4(baseRgb * (alpha * bandMask), alpha * bandMask);
                        vec4 edgePm = vec4(mix(baseRgb, vec3(1.0), 0.25) * (0.45 * alpha * innerEdge), 0.45 * alpha * innerEdge);
                        fillPm = compositePremul(bandPm, compositePremul(edgePm, hollowBg));
                    }
                    outPm = compositePremul(fillPm, outerPm);
                } else if (u_mode < 2.5) {
                    float size = max(min(u_size.x, u_size.y), 0.002);
                    vec2 p = (v_texCoords - vec2(0.5)) * u_size;
                    float r = length(p);
                    float rOut = size * 0.44;
                    float rIn = size * 0.23;
                    float rDot = size * 0.085;
                    float dRing = max(r - rOut, rIn - r);
                    float dDot = r - rDot;
                    float sd = min(dRing, dDot);
                    float outerMask = 1.0 - smoothstep(1.1 * pxWorld - aa, 1.1 * pxWorld + aa, sd);
                    float fillMask = 1.0 - smoothstep(-aa, aa, sd);
                    vec4 outerPm = vec4(vec3(0.05, 0.07, 0.10) * (0.88 * alpha * outerMask), 0.88 * alpha * outerMask);
                    vec4 fillPm = vec4(baseRgb * (alpha * fillMask), alpha * fillMask);
                    outPm = compositePremul(fillPm, outerPm);
                } else {
                    float w = max(u_size.x, 0.002);
                    float h = max(u_size.y, 0.002);
                    vec2 p = (v_texCoords - vec2(0.5)) * vec2(w, h);
                    float hy = h * (u_mode > 3.5 ? 0.36 : 0.44);
                    float rx = max(0.85 * pxWorld, w * 0.22);
                    float sd = length(vec2(p.x, p.y - clamp(p.y, -hy, hy))) - rx;
                    float outerMask = 1.0 - smoothstep(1.0 * pxWorld - aa, 1.0 * pxWorld + aa, sd);
                    float fillMask = 1.0 - smoothstep(-aa, aa, sd);
                    vec4 outerPm = vec4(vec3(0.05, 0.07, 0.10) * (0.85 * alpha * outerMask), 0.85 * alpha * outerMask);
                    vec4 fillPm = vec4(baseRgb * (alpha * fillMask), alpha * fillMask);
                    outPm = compositePremul(fillPm, outerPm);
                }

                outPm *= texAlpha;
                if (outPm.a < 0.002) discard;
                gl_FragColor = outPm;
            }
            """;

    public static final String BATCHED_VERTEX_SHADER = """
            attribute vec2 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            attribute vec4 a_sdfParams;
            uniform mat4 u_projTrans;
            varying vec4 v_color;
            varying vec2 v_texCoords;
            varying vec4 v_sdfParams;
            void main() {
                v_color = a_color;
                v_color.a = a_color.a * (255.0 / 254.0);
                v_texCoords = a_texCoord0;
                v_sdfParams = a_sdfParams;
                gl_Position = u_projTrans * vec4(a_position, 0.0, 1.0);
            }
            """;

    public static final String BATCHED_FRAGMENT_SHADER = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            uniform sampler2D u_texture;
            varying vec4 v_color;
            varying vec2 v_texCoords;
            varying vec4 v_sdfParams;

            float sdSegment(vec2 p, vec2 a, vec2 b) {
                vec2 pa = p - a;
                vec2 ba = b - a;
                float denom = max(dot(ba, ba), 0.000001);
                float h = clamp(dot(pa, ba) / denom, 0.0, 1.0);
                return length(pa - ba * h);
            }

            vec4 compositePremul(vec4 top, vec4 bottom) {
                return top + bottom * (1.0 - top.a);
            }

            void main() {
                float texAlpha = texture2D(u_texture, v_texCoords).a;
                float u_mode = v_sdfParams.x;
                vec2 u_size = v_sdfParams.yz;
                float u_pixelSize = v_sdfParams.w;

                float alpha = clamp(v_color.a, 0.0, 1.0);
                vec3 baseRgb = alpha > 0.001 ? clamp(v_color.rgb / alpha, 0.0, 1.0) : vec3(0.0);
                float pxWorld = max(u_pixelSize, 0.0001);
                float aa = max(0.85 * pxWorld, 0.0001);
                vec4 outPm = vec4(0.0);

                if (u_mode < 1.5) {
                    float w = max(u_size.x, 0.002);
                    float h = max(u_size.y, 0.002);
                    float pad = min(min(w, h) * 0.12, 2.0 * pxWorld);
                    float x0 = pad;
                    float x1 = max(x0 + 0.001, w - pad);
                    float len = x1 - x0;
                    float xs = clamp(x0 + min(len * 0.18, h * 0.65), x0 + len * 0.12, x1 - len * 0.25);
                    float hw = max(0.5 * pxWorld, h * 0.5 - pad);
                    float y0 = hw * 0.42;
                    float yt = min(hw * 0.25, max(0.75 * pxWorld, hw * 0.09));

                    float px = v_texCoords.x * w;
                    float py = (v_texCoords.y - 0.5) * h;
                    float ay = abs(py);
                    vec2 q = vec2(px, ay);

                    float d = sdSegment(q, vec2(x0, 0.0), vec2(x0, y0));
                    d = min(d, sdSegment(q, vec2(x0, y0), vec2(xs, hw)));
                    d = min(d, sdSegment(q, vec2(xs, hw), vec2(x1, yt)));
                    d = min(d, sdSegment(q, vec2(x1, yt), vec2(x1, 0.0)));

                    float profile = ay;
                    if (px >= x0 && px <= x1) {
                        if (px <= xs) {
                            float t = clamp((px - x0) / max(xs - x0, 0.0001), 0.0, 1.0);
                            profile = mix(y0, hw, t);
                        } else {
                            float t = clamp((px - xs) / max(x1 - xs, 0.0001), 0.0, 1.0);
                            profile = mix(hw, yt, t);
                        }
                    }
                    bool inside = (px >= x0 && px <= x1 && ay <= profile);
                    float sd = inside ? -d : d;

                    float strokeW = 1.2 * pxWorld;
                    float outerMask = 1.0 - smoothstep(strokeW - aa, strokeW + aa, sd);
                    float fillMask = 1.0 - smoothstep(-aa, aa, sd);

                    vec4 outerPm = vec4(vec3(0.05, 0.07, 0.10) * (0.86 * alpha * outerMask), 0.86 * alpha * outerMask);
                    vec4 fillPm;
                    if (u_mode < 0.5) {
                        float facet = py > 0.0 ? 1.12 : 0.91;
                        vec3 bodyRgb = clamp(baseRgb * facet, 0.0, 1.0);
                        float ridgeEnd = x0 + len * 0.80;
                        float ridgeMask = 1.0 - smoothstep(0.0, max(0.75 * pxWorld, hw * 0.10), ay);
                        ridgeMask *= smoothstep(x0, xs, px) * (1.0 - smoothstep(ridgeEnd - len * 0.12, ridgeEnd, px));
                        bodyRgb = mix(bodyRgb, mix(bodyRgb, vec3(1.0), 0.42), ridgeMask * 0.65);
                        fillPm = vec4(bodyRgb * (alpha * fillMask), alpha * fillMask);
                    } else {
                        float frameW = clamp(hw * 0.34, 1.5 * pxWorld, 4.0 * pxWorld);
                        float innerMask = 1.0 - smoothstep(-frameW - aa, -frameW + aa, sd);
                        float bandMask = clamp(fillMask - innerMask, 0.0, 1.0);
                        float innerEdge = (1.0 - smoothstep(-frameW - 1.0 * pxWorld, -frameW + 0.5 * pxWorld, sd)) * innerMask;
                        vec4 hollowBg = vec4(baseRgb * (0.16 * alpha * innerMask), 0.16 * alpha * innerMask);
                        vec4 bandPm = vec4(baseRgb * (alpha * bandMask), alpha * bandMask);
                        vec4 edgePm = vec4(mix(baseRgb, vec3(1.0), 0.25) * (0.45 * alpha * innerEdge), 0.45 * alpha * innerEdge);
                        fillPm = compositePremul(bandPm, compositePremul(edgePm, hollowBg));
                    }
                    outPm = compositePremul(fillPm, outerPm);
                } else if (u_mode < 2.5) {
                    float size = max(min(u_size.x, u_size.y), 0.002);
                    vec2 p = (v_texCoords - vec2(0.5)) * u_size;
                    float r = length(p);
                    float rOut = size * 0.44;
                    float rIn = size * 0.23;
                    float rDot = size * 0.085;
                    float dRing = max(r - rOut, rIn - r);
                    float dDot = r - rDot;
                    float sd = min(dRing, dDot);
                    float outerMask = 1.0 - smoothstep(1.1 * pxWorld - aa, 1.1 * pxWorld + aa, sd);
                    float fillMask = 1.0 - smoothstep(-aa, aa, sd);
                    vec4 outerPm = vec4(vec3(0.05, 0.07, 0.10) * (0.88 * alpha * outerMask), 0.88 * alpha * outerMask);
                    vec4 fillPm = vec4(baseRgb * (alpha * fillMask), alpha * fillMask);
                    outPm = compositePremul(fillPm, outerPm);
                } else {
                    float w = max(u_size.x, 0.002);
                    float h = max(u_size.y, 0.002);
                    vec2 p = (v_texCoords - vec2(0.5)) * vec2(w, h);
                    float hy = h * (u_mode > 3.5 ? 0.36 : 0.44);
                    float rx = max(0.85 * pxWorld, w * 0.22);
                    float sd = length(vec2(p.x, p.y - clamp(p.y, -hy, hy))) - rx;
                    float outerMask = 1.0 - smoothstep(1.0 * pxWorld - aa, 1.0 * pxWorld + aa, sd);
                    float fillMask = 1.0 - smoothstep(-aa, aa, sd);
                    vec4 outerPm = vec4(vec3(0.05, 0.07, 0.10) * (0.85 * alpha * outerMask), 0.85 * alpha * outerMask);
                    vec4 fillPm = vec4(baseRgb * (alpha * fillMask), alpha * fillMask);
                    outPm = compositePremul(fillPm, outerPm);
                }

                outPm *= texAlpha;
                if (outPm.a < 0.002) discard;
                gl_FragColor = outPm;
            }
            """;

    private ShaderProgram program;
    private ShaderProgram batchedProgram;
    private Mesh batchMesh;
    private float[] vertexBuffer;
    private int quadCount;
    private final Matrix4 combinedMatrix = new Matrix4();
    private Texture unitTexture;
    private boolean available;
    private boolean batchAvailable;

    public BoneSdfShader() {
        try {
            ShaderProgram compiled = new ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER);
            if (!compiled.isCompiled()) {
                EditorGlobals.logError("Unable to compile BoneSdfShader: " + compiled.getLog(), new RuntimeException());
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

            try {
                ShaderProgram batched = new ShaderProgram(BATCHED_VERTEX_SHADER, BATCHED_FRAGMENT_SHADER);
                if (batched.isCompiled()) {
                    Mesh mesh = new Mesh(false, MAX_QUADS * 4, MAX_QUADS * 6,
                            new VertexAttribute(VertexAttributes.Usage.Position, 2, "a_position"),
                            new VertexAttribute(VertexAttributes.Usage.ColorPacked, 4, "a_color"),
                            new VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0"),
                            new VertexAttribute(VertexAttributes.Usage.Generic, 4, "a_sdfParams"));
                    short[] indices = new short[MAX_QUADS * 6];
                    short v = 0;
                    for (int i = 0; i < indices.length; i += 6, v += 4) {
                        indices[i] = v;
                        indices[i + 1] = (short) (v + 1);
                        indices[i + 2] = (short) (v + 2);
                        indices[i + 3] = (short) (v + 2);
                        indices[i + 4] = (short) (v + 3);
                        indices[i + 5] = v;
                    }
                    mesh.setIndices(indices);
                    this.batchedProgram = batched;
                    this.batchMesh = mesh;
                    this.vertexBuffer = new float[MAX_QUADS * FLOATS_PER_QUAD];
                    this.batchAvailable = true;
                } else {
                    EditorGlobals.logError("Unable to compile batched BoneSdfShader (falling back to uniform mode): " + batched.getLog(), new RuntimeException());
                    batched.dispose();
                }
            } catch (Throwable batchEx) {
                EditorGlobals.logError("Failed to initialize batched BoneSdfShader mesh", batchEx);
            }
        } catch (Throwable ex) {
            EditorGlobals.logError("Failed to initialize BoneSdfShader", ex);
            dispose();
        }
    }

    public boolean isAvailable() {
        return this.available && this.program != null && this.unitTexture != null;
    }

    public boolean isBatchAvailable() {
        return this.batchAvailable && this.batchedProgram != null && this.batchMesh != null && this.unitTexture != null;
    }

    public void begin(LineRenderer batch) {
        if (isBatchAvailable()) {
            this.quadCount = 0;
            return;
        }
        if (batch != null && isAvailable() && batch.getShader() != this.program) {
            batch.setShader(this.program);
        }
    }

    public void end(LineRenderer batch) {
        if (isBatchAvailable()) {
            flushBatch(batch);
            return;
        }
        if (batch != null && batch.getShader() != null) {
            batch.setShader(null);
        }
    }

    public void flushBatch(LineRenderer batch) {
        if (!isBatchAvailable() || this.quadCount == 0 || batch == null) {
            return;
        }
        batch.flush();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        this.unitTexture.bind(0);
        this.batchedProgram.bind();
        this.combinedMatrix.set(batch.getProjectionMatrix()).mul(batch.getTransformMatrix());
        this.batchedProgram.setUniformMatrix("u_projTrans", this.combinedMatrix);
        this.batchedProgram.setUniformi("u_texture", 0);
        this.batchMesh.setVertices(this.vertexBuffer, 0, this.quadCount * FLOATS_PER_QUAD);
        this.batchMesh.render(this.batchedProgram, GL20.GL_TRIANGLES, 0, this.quadCount * 6);
        this.quadCount = 0;
    }

    private void appendQuad(
            LineRenderer batch,
            float x,
            float y,
            float originX,
            float originY,
            float width,
            float height,
            float rotationDeg,
            float mode,
            float pixelWorldSize) {
        if (this.quadCount >= MAX_QUADS) {
            flushBatch(batch);
        }
        float worldOriginX = x + originX;
        float worldOriginY = y + originY;
        float lx0 = -originX;
        float ly0 = -originY;
        float lx1 = width - originX;
        float ly1 = height - originY;
        float cos = MathUtils.cosDeg(rotationDeg);
        float sin = MathUtils.sinDeg(rotationDeg);

        float x0 = worldOriginX + lx0 * cos - ly0 * sin;
        float y0 = worldOriginY + lx0 * sin + ly0 * cos;
        float x1 = worldOriginX + lx1 * cos - ly0 * sin;
        float y1 = worldOriginY + lx1 * sin + ly0 * cos;
        float x2 = worldOriginX + lx1 * cos - ly1 * sin;
        float y2 = worldOriginY + lx1 * sin + ly1 * cos;
        float x3 = worldOriginX + lx0 * cos - ly1 * sin;
        float y3 = worldOriginY + lx0 * sin + ly1 * cos;

        float color = batch.getPackedColor();
        float px = Math.max(pixelWorldSize, 0.0001f);
        float[] buf = this.vertexBuffer;
        int idx = this.quadCount * FLOATS_PER_QUAD;

        buf[idx++] = x0; buf[idx++] = y0; buf[idx++] = color; buf[idx++] = 0.0f; buf[idx++] = 0.0f;
        buf[idx++] = mode; buf[idx++] = width; buf[idx++] = height; buf[idx++] = px;

        buf[idx++] = x1; buf[idx++] = y1; buf[idx++] = color; buf[idx++] = 1.0f; buf[idx++] = 0.0f;
        buf[idx++] = mode; buf[idx++] = width; buf[idx++] = height; buf[idx++] = px;

        buf[idx++] = x2; buf[idx++] = y2; buf[idx++] = color; buf[idx++] = 1.0f; buf[idx++] = 1.0f;
        buf[idx++] = mode; buf[idx++] = width; buf[idx++] = height; buf[idx++] = px;

        buf[idx++] = x3; buf[idx++] = y3; buf[idx++] = color; buf[idx++] = 0.0f; buf[idx++] = 1.0f;
        buf[idx++] = mode; buf[idx++] = width; buf[idx++] = height; buf[idx++] = px;

        this.quadCount++;
    }

    public void drawBone(
            LineRenderer batch,
            float x,
            float y,
            float width,
            float height,
            float rotationDeg,
            boolean constrained,
            float pixelWorldSize) {
        if (!isAvailable() || batch == null) {
            return;
        }
        float mode = constrained ? MODE_BONE_CONSTRAINED : MODE_BONE_SOLID;
        if (isBatchAvailable()) {
            appendQuad(batch, x, y, 0.0f, height * 0.5f, width, height, rotationDeg, mode, pixelWorldSize);
            return;
        }
        begin(batch);
        this.program.setUniformf("u_mode", mode);
        this.program.setUniformf("u_size", width, height);
        this.program.setUniformf("u_pixelSize", Math.max(pixelWorldSize, 0.0001f));
        batch.draw(this.unitTexture, x, y, 0.0f, height * 0.5f, width, height, 1.0f, 1.0f, rotationDeg, 0, 0, 1, 1, false, false);
        batch.flush();
    }

    public void drawRim(LineRenderer batch, float x, float y, float size, float pixelWorldSize) {
        if (!isAvailable() || batch == null) {
            return;
        }
        if (isBatchAvailable()) {
            appendQuad(batch, x, y, size * 0.5f, size * 0.5f, size, size, 0.0f, MODE_RIM, pixelWorldSize);
            return;
        }
        begin(batch);
        this.program.setUniformf("u_mode", MODE_RIM);
        this.program.setUniformf("u_size", size, size);
        this.program.setUniformf("u_pixelSize", Math.max(pixelWorldSize, 0.0001f));
        batch.draw(this.unitTexture, x, y, size * 0.5f, size * 0.5f, size, size, 1.0f, 1.0f, 0.0f, 0, 0, 1, 1, false, false);
        batch.flush();
    }

    public void drawNullBar(
            LineRenderer batch,
            float x,
            float y,
            float originX,
            float originY,
            float width,
            float height,
            float rotationDeg,
            boolean shortBar,
            float pixelWorldSize) {
        if (!isAvailable() || batch == null) {
            return;
        }
        float mode = shortBar ? MODE_NULL_SHORT : MODE_NULL_LONG;
        if (isBatchAvailable()) {
            appendQuad(batch, x, y, originX, originY, width, height, rotationDeg, mode, pixelWorldSize);
            return;
        }
        begin(batch);
        this.program.setUniformf("u_mode", mode);
        this.program.setUniformf("u_size", width, height);
        this.program.setUniformf("u_pixelSize", Math.max(pixelWorldSize, 0.0001f));
        batch.draw(this.unitTexture, x, y, originX, originY, width, height, 1.0f, 1.0f, rotationDeg, 0, 0, 1, 1, false, false);
        batch.flush();
    }

    public void dispose() {
        this.available = false;
        this.batchAvailable = false;
        this.quadCount = 0;
        if (this.program != null) {
            this.program.dispose();
            this.program = null;
        }
        if (this.batchedProgram != null) {
            this.batchedProgram.dispose();
            this.batchedProgram = null;
        }
        if (this.batchMesh != null) {
            this.batchMesh.dispose();
            this.batchMesh = null;
        }
        if (this.unitTexture != null) {
            this.unitTexture.dispose();
            this.unitTexture = null;
        }
    }
}
