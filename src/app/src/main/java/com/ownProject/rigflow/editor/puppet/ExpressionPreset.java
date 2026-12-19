package com.ownProject.rigflow.editor.puppet;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Reusable facial/outfit expression preset with parameter overrides, slot visibility toggles,
 * and smooth fade-in / fade-out durations.
 */
public record ExpressionPreset(
        String id,
        String name,
        Map<String, Float> paramOverrides,
        Map<String, Boolean> slotVisibility,
        float fadeInSec,
        float fadeOutSec) {

    public ExpressionPreset {
        Objects.requireNonNull(id, "id must not be null");
        name = (name == null || name.isBlank()) ? id : name.trim();
        paramOverrides = paramOverrides == null ? Map.of() : Map.copyOf(paramOverrides);
        slotVisibility = slotVisibility == null ? Map.of() : Map.copyOf(slotVisibility);
        fadeInSec = Math.max(0.0f, Float.isFinite(fadeInSec) ? fadeInSec : 0.25f);
        fadeOutSec = Math.max(0.0f, Float.isFinite(fadeOutSec) ? fadeOutSec : 0.25f);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(160);
        sb.append("{\"id\":\"").append(escape(id)).append('"')
                .append(",\"name\":\"").append(escape(name)).append('"')
                .append(",\"fadeInSec\":").append(fadeInSec)
                .append(",\"fadeOutSec\":").append(fadeOutSec)
                .append(",\"params\":{");
        boolean first = true;
        for (Map.Entry<String, Float> e : paramOverrides.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(escape(e.getKey())).append("\":").append(e.getValue());
        }
        sb.append("},\"slots\":{");
        first = true;
        for (Map.Entry<String, Boolean> e : slotVisibility.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(escape(e.getKey())).append("\":").append(e.getValue());
        }
        sb.append("}}");
        return sb.toString();
    }

    public static ExpressionPreset fromJson(String json) {
        JsonValue obj = new JsonReader().parse(json);
        Map<String, Float> params = new LinkedHashMap<>();
        JsonValue pn = obj.get("params");
        if (pn != null) {
            for (JsonValue c = pn.child; c != null; c = c.next) {
                params.put(c.name, c.asFloat());
            }
        }
        Map<String, Boolean> slots = new LinkedHashMap<>();
        JsonValue sn = obj.get("slots");
        if (sn != null) {
            for (JsonValue c = sn.child; c != null; c = c.next) {
                slots.put(c.name, c.asBoolean());
            }
        }
        return new ExpressionPreset(
                obj.getString("id", ""),
                obj.getString("name", ""),
                params,
                slots,
                obj.getFloat("fadeInSec", 0.25f),
                obj.getFloat("fadeOutSec", 0.25f));
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
