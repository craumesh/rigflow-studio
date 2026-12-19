package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.ownProject.rigflow.editor.live.StagePostProcessConfig;

/**
 * Optional post-process GLSL shader pass (Bloom threshold/blur + Silhouette Outline)
 * driven by {@link StagePostProcessConfig}. Stays completely inactive with zero GPU allocation
 * whenever {@code StagePostProcessConfig.active().enabled == false}.
 */
public final class StagePostProcessPass {
    public static final String VERT_PASSTHROUGH = """
            attribute vec4 a_position;
            attribute vec2 a_texCoord0;
            varying vec2 v_texCoords;
            void main() {
                v_texCoords = a_texCoord0;
                gl_Position = a_position;
            }
            """;

    public static final String VERT_SPRITE_BATCH = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec2 v_texCoords;
            void main() {
                v_texCoords = a_texCoord0;
                gl_Position = u_projTrans * a_position;
            }
            """;

    public static final String FRAG_BLOOM_EXTRACT_AND_BLUR = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_texCoords;
            uniform sampler2D u_texture;
            uniform vec2 u_texelSize;
            uniform float u_threshold;
            uniform float u_intensity;
            void main() {
                vec4 base = texture2D(u_texture, v_texCoords);
                vec3 accum = vec3(0.0);
                float total = 0.0;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        vec2 uv = v_texCoords + vec2(float(dx), float(dy)) * u_texelSize * 2.0;
                        vec3 s = texture2D(u_texture, uv).rgb;
                        float luma = dot(s, vec3(0.2126, 0.7152, 0.0722));
                        float w = exp(-0.25 * float(dx * dx + dy * dy));
                        accum += s * max(0.0, luma - u_threshold) * w;
                        total += w;
                    }
                }
                vec3 bloom = (accum / max(total, 0.0001)) * u_intensity;
                gl_FragColor = vec4(base.rgb + bloom, base.a);
            }
            """;

    public static final String FRAG_SILHOUETTE_OUTLINE = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_texCoords;
            uniform sampler2D u_texture;
            uniform vec2 u_texelSize;
            uniform float u_thickness;
            uniform vec4 u_outlineColor;
            void main() {
                vec4 base = texture2D(u_texture, v_texCoords);
                if (base.a > 0.05) {
                    gl_FragColor = base;
                    return;
                }
                float r = max(1.0, u_thickness);
                float maxA = 0.0;
                maxA = max(maxA, texture2D(u_texture, v_texCoords + vec2( r, 0.0) * u_texelSize).a);
                maxA = max(maxA, texture2D(u_texture, v_texCoords + vec2(-r, 0.0) * u_texelSize).a);
                maxA = max(maxA, texture2D(u_texture, v_texCoords + vec2(0.0,  r) * u_texelSize).a);
                maxA = max(maxA, texture2D(u_texture, v_texCoords + vec2(0.0, -r) * u_texelSize).a);
                if (maxA > 0.1) {
                    gl_FragColor = vec4(u_outlineColor.rgb, u_outlineColor.a * maxA);
                } else {
                    gl_FragColor = vec4(0.0);
                }
            }
            """;

    private static FrameBuffer sceneFbo;
    private static int fboW;
    private static int fboH;
    private static ShaderProgram bloomProgram;
    private static ShaderProgram outlineProgram;
    private static SpriteBatch postBatch;
    private static final Matrix4 ORTHO = new Matrix4();
    private static boolean captureOpen;

    private StagePostProcessPass() {}

    public static boolean isActive() {
        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        return cfg.enabled && (cfg.bloomEnabled || cfg.outlineEnabled);
    }

    public static boolean isBloomActive() {
        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        return cfg.enabled && cfg.bloomEnabled && cfg.bloomIntensity > 1.0E-4f;
    }

    public static boolean isOutlineActive() {
        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        return cfg.enabled && cfg.outlineEnabled && cfg.outlineThickness > 0.01f;
    }

    public static boolean hasAllocatedGpuResources() {
        return sceneFbo != null || bloomProgram != null || outlineProgram != null || postBatch != null;
    }

    /** Begins offscreen FBO capture with stencil support. Zero-cost false return when disabled. */
    public static boolean beginCapture(int width, int height) {
        if (!isActive() || Gdx.gl == null || width <= 0 || height <= 0) {
            return false;
        }
        try {
            ensureResources(width, height);
            if (sceneFbo == null || postBatch == null) {
                return false;
            }
            if (isBloomActive() && (bloomProgram == null || !bloomProgram.isCompiled())
                    && (!isOutlineActive() || outlineProgram == null || !outlineProgram.isCompiled())) {
                return false;
            }
            if (isOutlineActive() && (outlineProgram == null || !outlineProgram.isCompiled())
                    && (!isBloomActive() || bloomProgram == null || !bloomProgram.isCompiled())) {
                return false;
            }
            sceneFbo.begin();
            Gdx.gl.glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
            Gdx.gl.glClearStencil(0);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_STENCIL_BUFFER_BIT);
            captureOpen = true;
            return true;
        } catch (Throwable ignored) {
            captureOpen = false;
            return false;
        }
    }

    /** Ends FBO capture and composites Outline / Bloom passes onto the active framebuffer. */
    public static void endAndComposite(int viewportWidth, int viewportHeight) {
        if (!captureOpen || sceneFbo == null || postBatch == null) {
            return;
        }
        captureOpen = false;
        try {
            sceneFbo.end();
        } catch (Throwable ignored) {
            return;
        }
        if (Gdx.gl == null || viewportWidth <= 0 || viewportHeight <= 0) {
            return;
        }
        Texture tex = sceneFbo.getColorBufferTexture();
        if (tex == null) {
            return;
        }
        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        float invW = 1.0f / Math.max(1, fboW);
        float invH = 1.0f / Math.max(1, fboH);
        ORTHO.setToOrtho2D(0.0f, 0.0f, viewportWidth, viewportHeight);

        postBatch.setProjectionMatrix(ORTHO);
        postBatch.enableBlending();
        postBatch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        postBatch.begin();
        if (isOutlineActive() && outlineProgram != null && outlineProgram.isCompiled()) {
            postBatch.setShader(outlineProgram);
            outlineProgram.setUniformf("u_texelSize", invW, invH);
            outlineProgram.setUniformf("u_thickness", cfg.outlineThickness);
            outlineProgram.setUniformf("u_outlineColor",
                    cfg.outlineColor.r, cfg.outlineColor.g, cfg.outlineColor.b, cfg.outlineColor.a);
            postBatch.draw(tex, 0, 0, viewportWidth, viewportHeight, 0, 0, fboW, fboH, false, true);
            postBatch.flush();
        }
        if (isBloomActive() && bloomProgram != null && bloomProgram.isCompiled()) {
            postBatch.setShader(bloomProgram);
            bloomProgram.setUniformf("u_texelSize", invW, invH);
            bloomProgram.setUniformf("u_threshold", cfg.bloomThreshold);
            bloomProgram.setUniformf("u_intensity", cfg.bloomIntensity);
            postBatch.draw(tex, 0, 0, viewportWidth, viewportHeight, 0, 0, fboW, fboH, false, true);
            postBatch.flush();
        }
        postBatch.setShader(null);
        postBatch.end();
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** Safely disposes all lazily allocated GPU objects. */
    public static void dispose() {
        captureOpen = false;
        if (sceneFbo != null) {
            try { sceneFbo.dispose(); } catch (Throwable ignored) {}
            sceneFbo = null;
        }
        if (bloomProgram != null) {
            try { bloomProgram.dispose(); } catch (Throwable ignored) {}
            bloomProgram = null;
        }
        if (outlineProgram != null) {
            try { outlineProgram.dispose(); } catch (Throwable ignored) {}
            outlineProgram = null;
        }
        if (postBatch != null) {
            try { postBatch.dispose(); } catch (Throwable ignored) {}
            postBatch = null;
        }
        fboW = 0;
        fboH = 0;
    }

    private static void ensureResources(int width, int height) {
        if (sceneFbo == null || fboW != width || fboH != height) {
            if (sceneFbo != null) {
                sceneFbo.dispose();
            }
            sceneFbo = new FrameBuffer(Pixmap.Format.RGBA8888, width, height, false, true);
            fboW = width;
            fboH = height;
        }
        if (postBatch == null) {
            postBatch = new SpriteBatch();
        }
        if (isBloomActive() && bloomProgram == null) {
            bloomProgram = new ShaderProgram(VERT_SPRITE_BATCH, FRAG_BLOOM_EXTRACT_AND_BLUR);
        }
        if (isOutlineActive() && outlineProgram == null) {
            outlineProgram = new ShaderProgram(VERT_SPRITE_BATCH, FRAG_SILHOUETTE_OUTLINE);
        }
    }
}
