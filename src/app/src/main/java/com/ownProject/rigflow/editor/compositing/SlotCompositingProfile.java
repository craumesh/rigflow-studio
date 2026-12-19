package com.ownProject.rigflow.editor.compositing;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Per-slot advanced compositing metadata: extended blend mode, multi-source &amp; inverted
 * stencil masking, and optional emissive/normal multi-pass texture hooks.
 */
public record SlotCompositingProfile(
        String skeletonName,
        String slotName,
        ExtendedBlendMode blendMode,
        List<String> maskSourceSlots,
        boolean invertMask,
        String emissiveTexturePath,
        float emissiveStrength,
        String normalMapPath,
        float rimLightStrength) {

    public SlotCompositingProfile {
        skeletonName = skeletonName == null ? "" : skeletonName;
        Objects.requireNonNull(slotName, "slotName must not be null");
        blendMode = blendMode == null ? ExtendedBlendMode.NORMAL : blendMode;
        maskSourceSlots = maskSourceSlots == null ? List.of() : List.copyOf(maskSourceSlots);
        emissiveTexturePath = emissiveTexturePath == null ? "" : emissiveTexturePath.trim();
        emissiveStrength = clamp(emissiveStrength, 0.0f, 2.0f);
        normalMapPath = normalMapPath == null ? "" : normalMapPath.trim();
        rimLightStrength = clamp(rimLightStrength, 0.0f, 1.0f);
    }

    public boolean hasMask() {
        return !this.maskSourceSlots.isEmpty();
    }

    public boolean hasExtendedBlend() {
        return this.blendMode != ExtendedBlendMode.NORMAL;
    }

    public boolean hasMaterialMaps() {
        return !this.emissiveTexturePath.isEmpty() || !this.normalMapPath.isEmpty();
    }

    public SlotCompositingProfile withBlendMode(ExtendedBlendMode next) {
        return new SlotCompositingProfile(skeletonName, slotName, next, maskSourceSlots, invertMask,
                emissiveTexturePath, emissiveStrength, normalMapPath, rimLightStrength);
    }

    public SlotCompositingProfile withMasks(List<String> nextMasks, boolean nextInvert) {
        return new SlotCompositingProfile(skeletonName, slotName, blendMode, nextMasks, nextInvert,
                emissiveTexturePath, emissiveStrength, normalMapPath, rimLightStrength);
    }

    public SlotCompositingProfile withMaterials(String emissive, float emissiveStr, String normal, float rimStr) {
        return new SlotCompositingProfile(skeletonName, slotName, blendMode, maskSourceSlots, invertMask,
                emissive, emissiveStr, normal, rimStr);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(220);
        appendJson(sb, this);
        return sb.toString();
    }

    public static SlotCompositingProfile fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Compositing profile JSON must not be blank");
        }
        return parseObject(new JsonReader().parse(json));
    }

    public static String toJsonArray(List<SlotCompositingProfile> profiles) {
        StringBuilder sb = new StringBuilder(Math.max(64, profiles.size() * 200));
        sb.append("[\n");
        for (int i = 0; i < profiles.size(); i++) {
            if (i > 0) {
                sb.append(",\n");
            }
            appendJson(sb, profiles.get(i));
        }
        sb.append("\n]");
        return sb.toString();
    }

    public static List<SlotCompositingProfile> fromJsonArray(String json) {
        List<SlotCompositingProfile> out = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return out;
        }
        JsonValue root = new JsonReader().parse(json);
        if (root == null) {
            return out;
        }
        if (root.isObject()) {
            out.add(parseObject(root));
            return out;
        }
        for (JsonValue item = root.child; item != null; item = item.next) {
            out.add(parseObject(item));
        }
        return out;
    }

    private static void appendJson(StringBuilder sb, SlotCompositingProfile p) {
        sb.append("{\"skeletonName\":\"").append(escape(p.skeletonName)).append('"')
                .append(",\"slotName\":\"").append(escape(p.slotName)).append('"')
                .append(",\"blendMode\":\"").append(p.blendMode.name()).append('"')
                .append(",\"maskSourceSlots\":[");
        for (int i = 0; i < p.maskSourceSlots.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(escape(p.maskSourceSlots.get(i))).append('"');
        }
        sb.append(']')
                .append(",\"invertMask\":").append(p.invertMask)
                .append(",\"emissiveTexturePath\":\"").append(escape(p.emissiveTexturePath)).append('"')
                .append(",\"emissiveStrength\":").append(p.emissiveStrength)
                .append(",\"normalMapPath\":\"").append(escape(p.normalMapPath)).append('"')
                .append(",\"rimLightStrength\":").append(p.rimLightStrength)
                .append('}');
    }

    private static SlotCompositingProfile parseObject(JsonValue obj) {
        List<String> masks = new ArrayList<>();
        JsonValue arr = obj.get("maskSourceSlots");
        if (arr != null && arr.isArray()) {
            for (JsonValue m = arr.child; m != null; m = m.next) {
                String name = m.asString();
                if (name != null && !name.isBlank()) {
                    masks.add(name);
                }
            }
        }
        return new SlotCompositingProfile(
                obj.getString("skeletonName", ""),
                obj.getString("slotName", ""),
                ExtendedBlendMode.fromName(obj.getString("blendMode", "NORMAL")),
                masks,
                obj.getBoolean("invertMask", false),
                obj.getString("emissiveTexturePath", ""),
                obj.getFloat("emissiveStrength", 0.0f),
                obj.getString("normalMapPath", ""),
                obj.getFloat("rimLightStrength", 0.0f));
    }

    private static String escape(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    private static float clamp(float v, float min, float max) {
        if (!Float.isFinite(v)) {
            return min;
        }
        return Math.max(min, Math.min(max, v));
    }
}
