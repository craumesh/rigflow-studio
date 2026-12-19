package com.ownProject.rigflow.editor.puppet;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java RGB↔HSV palette swap and per-slot tint profile for skin/outfit color variations.
 */
public record PaletteSwapProfile(
        String id,
        String name,
        String skeletonName,
        Map<String, String> slotTintHex,
        float hueShiftDeg,
        float saturationMul,
        float brightnessMul) {

    public PaletteSwapProfile {
        Objects.requireNonNull(id, "id must not be null");
        name = (name == null || name.isBlank()) ? id : name.trim();
        skeletonName = skeletonName == null ? "" : skeletonName;
        slotTintHex = slotTintHex == null ? Map.of() : Map.copyOf(slotTintHex);
        hueShiftDeg = Float.isFinite(hueShiftDeg) ? hueShiftDeg : 0.0f;
        saturationMul = Math.max(0.0f, Float.isFinite(saturationMul) ? saturationMul : 1.0f);
        brightnessMul = Math.max(0.0f, Float.isFinite(brightnessMul) ? brightnessMul : 1.0f);
    }

    public Color applyToColor(Color source, Color out) {
        Color src = source != null ? source : Color.WHITE;
        Color dst = out != null ? out : new Color();
        float r = src.r;
        float g = src.g;
        float b = src.b;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        float h = 0.0f;
        if (delta > 1.0E-5f) {
            if (max == r) {
                h = 60.0f * (((g - b) / delta) % 6.0f);
            } else if (max == g) {
                h = 60.0f * (((b - r) / delta) + 2.0f);
            } else {
                h = 60.0f * (((r - g) / delta) + 4.0f);
            }
        }
        if (h < 0.0f) h += 360.0f;
        float s = max > 1.0E-5f ? delta / max : 0.0f;
        float v = max;

        h = (h + this.hueShiftDeg) % 360.0f;
        if (h < 0.0f) h += 360.0f;
        s = Math.max(0.0f, Math.min(1.0f, s * this.saturationMul));
        v = Math.max(0.0f, Math.min(1.0f, v * this.brightnessMul));

        float c = v * s;
        float x = c * (1.0f - Math.abs(((h / 60.0f) % 2.0f) - 1.0f));
        float m = v - c;
        float nr, ng, nb;
        if (h < 60.0f) { nr = c; ng = x; nb = 0.0f; }
        else if (h < 120.0f) { nr = x; ng = c; nb = 0.0f; }
        else if (h < 180.0f) { nr = 0.0f; ng = c; nb = x; }
        else if (h < 240.0f) { nr = 0.0f; ng = x; nb = c; }
        else if (h < 300.0f) { nr = x; ng = 0.0f; nb = c; }
        else { nr = c; ng = 0.0f; nb = x; }

        return dst.set(nr + m, ng + m, nb + m, src.a);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(160);
        sb.append("{\"id\":\"").append(escape(id)).append('"')
                .append(",\"name\":\"").append(escape(name)).append('"')
                .append(",\"skeletonName\":\"").append(escape(skeletonName)).append('"')
                .append(",\"hueShiftDeg\":").append(hueShiftDeg)
                .append(",\"saturationMul\":").append(saturationMul)
                .append(",\"brightnessMul\":").append(brightnessMul)
                .append(",\"slotTints\":{");
        boolean first = true;
        for (Map.Entry<String, String> e : slotTintHex.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(escape(e.getKey())).append("\":\"").append(escape(e.getValue())).append('"');
        }
        sb.append("}}");
        return sb.toString();
    }

    public static PaletteSwapProfile fromJson(String json) {
        JsonValue obj = new JsonReader().parse(json);
        Map<String, String> tints = new LinkedHashMap<>();
        JsonValue tn = obj.get("slotTints");
        if (tn != null) {
            for (JsonValue c = tn.child; c != null; c = c.next) {
                tints.put(c.name, c.asString());
            }
        }
        return new PaletteSwapProfile(
                obj.getString("id", ""),
                obj.getString("name", ""),
                obj.getString("skeletonName", ""),
                tints,
                obj.getFloat("hueShiftDeg", 0.0f),
                obj.getFloat("saturationMul", 1.0f),
                obj.getFloat("brightnessMul", 1.0f));
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
