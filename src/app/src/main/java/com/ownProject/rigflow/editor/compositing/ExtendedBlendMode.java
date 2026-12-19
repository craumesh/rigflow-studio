package com.ownProject.rigflow.editor.compositing;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.ownProject.rigflow.editor.runtime.BlendMode;

/**
 * Extended compositing blend modes layered cleanly on top of the legacy 4-value {@link BlendMode}
 * enum so Kryo binary layouts and legacy project exports remain 100% compatible.
 */
public enum ExtendedBlendMode {
    NORMAL("Normal", "norm", BlendMode.normal, GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA),
    ADDITIVE("Additive", "lddg", BlendMode.additive, GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE),
    MULTIPLY("Multiply", "mul ", BlendMode.multiply, GL20.GL_DST_COLOR, GL20.GL_DST_COLOR, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA),
    SCREEN("Screen", "scrn", BlendMode.screen, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_COLOR, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA),
    OVERLAY("Overlay", "over", BlendMode.screen, GL20.GL_DST_COLOR, GL20.GL_DST_COLOR, GL20.GL_SRC_COLOR, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA),
    SOFT_LIGHT("Soft Light", "sLit", BlendMode.screen, GL20.GL_DST_COLOR, GL20.GL_DST_COLOR, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA),
    GLOW("Glow (Linear Dodge)", "glow", BlendMode.additive, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ZERO, GL20.GL_ONE),
    DESTINATION_IN("Mask In (Dest-In)", "dstI", BlendMode.normal, GL20.GL_ZERO, GL20.GL_ZERO, GL20.GL_SRC_ALPHA, GL20.GL_ZERO, GL20.GL_SRC_ALPHA);

    public final String displayName;
    public final String psdKey;
    public final BlendMode legacyFallback;
    public final int srcRgb;
    public final int srcRgbPma;
    public final int dstRgb;
    public final int srcAlpha;
    public final int dstAlpha;

    ExtendedBlendMode(
            String displayName,
            String psdKey,
            BlendMode legacyFallback,
            int srcRgb,
            int srcRgbPma,
            int dstRgb,
            int srcAlpha,
            int dstAlpha) {
        this.displayName = displayName;
        this.psdKey = psdKey;
        this.legacyFallback = legacyFallback;
        this.srcRgb = srcRgb;
        this.srcRgbPma = srcRgbPma;
        this.dstRgb = dstRgb;
        this.srcAlpha = srcAlpha;
        this.dstAlpha = dstAlpha;
    }

    public boolean isExtended() {
        return this == OVERLAY || this == SOFT_LIGHT || this == GLOW || this == DESTINATION_IN;
    }

    public void applyGlBlend(boolean premultipliedAlpha) {
        int src = premultipliedAlpha ? this.srcRgbPma : this.srcRgb;
        if (Gdx.gl != null) {
            Gdx.gl.glBlendFuncSeparate(src, this.dstRgb, this.srcAlpha, this.dstAlpha);
        }
    }

    public static ExtendedBlendMode fromPsdKey(String key) {
        if (key == null || key.isBlank()) {
            return NORMAL;
        }
        return switch (key) {
            case "mul ", "dark", "idiv" -> MULTIPLY;
            case "scrn", "lite" -> SCREEN;
            case "over", "hLit" -> OVERLAY;
            case "sLit" -> SOFT_LIGHT;
            case "lddg", "div " -> GLOW;
            case "dstI" -> DESTINATION_IN;
            case "add " -> ADDITIVE;
            default -> NORMAL;
        };
    }

    public static ExtendedBlendMode fromName(String name) {
        if (name == null || name.isBlank()) {
            return NORMAL;
        }
        for (ExtendedBlendMode mode : values()) {
            if (mode.name().equalsIgnoreCase(name.trim())) {
                return mode;
            }
        }
        return NORMAL;
    }
}
