package com.ownProject.rigflow.editor.physics;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraintData;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Serializable editor configuration for a 2D spring physics bone chain.
 * Stored in {@link SpringPhysicsManager} (Kryo-safe sidecar) without altering legacy project fields.
 */
public record SpringPhysicsConfig(
        String id,
        String name,
        String skeletonName,
        List<String> boneNames,
        boolean enabled,
        int order,
        float inertia,
        float strength,
        float damping,
        float mass,
        float gravityX,
        float gravityY,
        float windX,
        float windY,
        float windFrequency,
        float minAngleDeg,
        float maxAngleDeg,
        float rotateMix,
        float translateMix,
        float scaleMix,
        float limitTranslation,
        float stepRate) {

    public enum Preset {
        HAIR_SILKY("Hair (Silky)", 0.58f, 9.5f, 0.24f, 1.0f, -260.0f, -55.0f, 55.0f, 1.0f, 0.0f, 0.0f),
        HAIR_BOUNCY("Hair (Bouncy)", 0.65f, 14.0f, 0.14f, 0.9f, -220.0f, -70.0f, 70.0f, 1.0f, 0.0f, 0.18f),
        RIBBON_CAPE("Ribbon / Cape", 0.72f, 7.0f, 0.18f, 1.1f, -340.0f, -95.0f, 95.0f, 1.0f, 0.0f, 0.0f),
        SOFT_JIGGLE("Soft Jiggle", 0.55f, 16.0f, 0.18f, 0.8f, -120.0f, -35.0f, 35.0f, 0.65f, 0.45f, 0.35f),
        TAIL_HEAVY("Tail (Heavy)", 0.62f, 8.5f, 0.28f, 1.4f, -300.0f, -65.0f, 65.0f, 1.0f, 0.0f, 0.0f),
        EARS_SPRINGY("Ears (Springy)", 0.48f, 18.0f, 0.20f, 0.7f, -150.0f, -45.0f, 45.0f, 1.0f, 0.0f, 0.15f);

        public final String label;
        public final float inertia;
        public final float strength;
        public final float damping;
        public final float mass;
        public final float gravityY;
        public final float minAngleDeg;
        public final float maxAngleDeg;
        public final float rotateMix;
        public final float translateMix;
        public final float scaleMix;

        Preset(String label, float inertia, float strength, float damping, float mass,
                float gravityY, float minAngleDeg, float maxAngleDeg,
                float rotateMix, float translateMix, float scaleMix) {
            this.label = label;
            this.inertia = inertia;
            this.strength = strength;
            this.damping = damping;
            this.mass = mass;
            this.gravityY = gravityY;
            this.minAngleDeg = minAngleDeg;
            this.maxAngleDeg = maxAngleDeg;
            this.rotateMix = rotateMix;
            this.translateMix = translateMix;
            this.scaleMix = scaleMix;
        }
    }

    public SpringPhysicsConfig {
        Objects.requireNonNull(id, "id must not be null");
        name = (name == null || name.isBlank()) ? "Spring Chain" : name.trim();
        skeletonName = skeletonName == null ? "" : skeletonName;
        boneNames = boneNames == null ? List.of() : List.copyOf(boneNames);
        inertia = clamp(inertia, 0.0f, 1.0f);
        strength = clamp(strength, 0.5f, 120.0f);
        damping = clamp(damping, 0.0f, 1.0f);
        mass = Math.max(0.05f, Float.isFinite(mass) ? mass : 1.0f);
        gravityX = finite(gravityX);
        gravityY = finite(gravityY);
        windX = finite(windX);
        windY = finite(windY);
        windFrequency = clamp(windFrequency, 0.0f, 20.0f);
        minAngleDeg = clamp(minAngleDeg, -180.0f, 180.0f);
        maxAngleDeg = clamp(maxAngleDeg, -180.0f, 180.0f);
        if (minAngleDeg > maxAngleDeg) {
            float mid = 0.5f * (minAngleDeg + maxAngleDeg);
            minAngleDeg = mid;
            maxAngleDeg = mid;
        }
        rotateMix = clamp(rotateMix, 0.0f, 1.0f);
        translateMix = clamp(translateMix, 0.0f, 1.0f);
        scaleMix = clamp(scaleMix, 0.0f, 1.0f);
        limitTranslation = Math.max(0.0f, finite(limitTranslation));
        stepRate = clamp(stepRate, 15.0f, 240.0f);
    }

    public static SpringPhysicsConfig fromPreset(String id, String name, String skeletonName, List<String> boneNames, Preset preset) {
        Preset p = preset == null ? Preset.HAIR_SILKY : preset;
        return new SpringPhysicsConfig(
                id,
                name,
                skeletonName,
                boneNames,
                true,
                1000,
                p.inertia,
                p.strength,
                p.damping,
                p.mass,
                0.0f,
                p.gravityY,
                0.0f,
                0.0f,
                1.5f,
                p.minAngleDeg,
                p.maxAngleDeg,
                p.rotateMix,
                p.translateMix,
                p.scaleMix,
                25.0f,
                60.0f);
    }

    public SpringPhysicsConfig withEnabled(boolean nextEnabled) {
        return new SpringPhysicsConfig(id, name, skeletonName, boneNames, nextEnabled, order,
                inertia, strength, damping, mass, gravityX, gravityY, windX, windY, windFrequency,
                minAngleDeg, maxAngleDeg, rotateMix, translateMix, scaleMix, limitTranslation, stepRate);
    }

    public SpringPhysicsConfig withParams(float nextInertia, float nextStrength, float nextDamping,
            float nextGravityY, float nextWindX, float nextRotateMix, float nextScaleMix) {
        return new SpringPhysicsConfig(id, name, skeletonName, boneNames, enabled, order,
                nextInertia, nextStrength, nextDamping, mass, gravityX, nextGravityY, nextWindX, windY, windFrequency,
                minAngleDeg, maxAngleDeg, nextRotateMix, translateMix, nextScaleMix, limitTranslation, stepRate);
    }

    public SpringPhysicsConfig withPreset(Preset preset) {
        return fromPreset(id, name, skeletonName, boneNames, preset);
    }

    public SpringPhysicsConstraintData toConstraintData(SkeletonData skeletonData) {
        SpringPhysicsConstraintData data = new SpringPhysicsConstraintData(this.name);
        applyTo(data, skeletonData);
        return data;
    }

    public void applyTo(SpringPhysicsConstraintData data, SkeletonData skeletonData) {
        data.name = this.name;
        data.order = this.order;
        data.inertia = this.inertia;
        data.strength = this.strength;
        data.damping = this.damping;
        data.mass = this.mass;
        data.gravityX = this.gravityX;
        data.gravityY = this.gravityY;
        data.windX = this.windX;
        data.windY = this.windY;
        data.windFrequency = this.windFrequency;
        data.minAngleDeg = this.minAngleDeg;
        data.maxAngleDeg = this.maxAngleDeg;
        data.rotateMix = this.rotateMix;
        data.translateMix = this.translateMix;
        data.scaleMix = this.scaleMix;
        data.limitTranslation = this.limitTranslation;
        data.stepRate = this.stepRate;
        data.bones.clear();
        if (skeletonData != null) {
            for (String boneName : this.boneNames) {
                BoneData boneData = skeletonData.findBone(boneName);
                if (boneData != null) {
                    data.bones.add(boneData);
                }
            }
        }
        data.clamp();
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(320);
        appendJsonObject(sb, this);
        return sb.toString();
    }

    public static SpringPhysicsConfig fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Spring physics JSON must not be blank");
        }
        return parseObject(new JsonReader().parse(json));
    }

    public static String toJsonArray(List<SpringPhysicsConfig> configs) {
        StringBuilder sb = new StringBuilder(Math.max(64, configs.size() * 280));
        sb.append("[\n");
        for (int i = 0; i < configs.size(); i++) {
            if (i > 0) {
                sb.append(",\n");
            }
            appendJsonObject(sb, configs.get(i));
        }
        sb.append("\n]");
        return sb.toString();
    }

    public static List<SpringPhysicsConfig> fromJsonArray(String json) {
        List<SpringPhysicsConfig> out = new ArrayList<>();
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

    private static void appendJsonObject(StringBuilder sb, SpringPhysicsConfig c) {
        sb.append("{\"id\":\"").append(escape(c.id)).append('"')
                .append(",\"name\":\"").append(escape(c.name)).append('"')
                .append(",\"skeletonName\":\"").append(escape(c.skeletonName)).append('"')
                .append(",\"bones\":[");
        for (int i = 0; i < c.boneNames.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(escape(c.boneNames.get(i))).append('"');
        }
        sb.append(']')
                .append(",\"enabled\":").append(c.enabled)
                .append(",\"order\":").append(c.order)
                .append(",\"inertia\":").append(c.inertia)
                .append(",\"strength\":").append(c.strength)
                .append(",\"damping\":").append(c.damping)
                .append(",\"mass\":").append(c.mass)
                .append(",\"gravityX\":").append(c.gravityX)
                .append(",\"gravityY\":").append(c.gravityY)
                .append(",\"windX\":").append(c.windX)
                .append(",\"windY\":").append(c.windY)
                .append(",\"windFrequency\":").append(c.windFrequency)
                .append(",\"minAngleDeg\":").append(c.minAngleDeg)
                .append(",\"maxAngleDeg\":").append(c.maxAngleDeg)
                .append(",\"rotateMix\":").append(c.rotateMix)
                .append(",\"translateMix\":").append(c.translateMix)
                .append(",\"scaleMix\":").append(c.scaleMix)
                .append(",\"limitTranslation\":").append(c.limitTranslation)
                .append(",\"stepRate\":").append(c.stepRate)
                .append('}');
    }

    private static SpringPhysicsConfig parseObject(JsonValue obj) {
        List<String> bones = new ArrayList<>();
        JsonValue arr = obj.get("bones");
        if (arr != null && arr.isArray()) {
            for (JsonValue b = arr.child; b != null; b = b.next) {
                String name = b.asString();
                if (name != null && !name.isBlank()) {
                    bones.add(name);
                }
            }
        }
        return new SpringPhysicsConfig(
                obj.getString("id", ""),
                obj.getString("name", "Spring Chain"),
                obj.getString("skeletonName", ""),
                bones,
                obj.getBoolean("enabled", true),
                obj.getInt("order", 1000),
                obj.getFloat("inertia", 0.5f),
                obj.getFloat("strength", 12.0f),
                obj.getFloat("damping", 0.25f),
                obj.getFloat("mass", 1.0f),
                obj.getFloat("gravityX", 0.0f),
                obj.getFloat("gravityY", -300.0f),
                obj.getFloat("windX", 0.0f),
                obj.getFloat("windY", 0.0f),
                obj.getFloat("windFrequency", 1.5f),
                obj.getFloat("minAngleDeg", -90.0f),
                obj.getFloat("maxAngleDeg", 90.0f),
                obj.getFloat("rotateMix", 1.0f),
                obj.getFloat("translateMix", 0.0f),
                obj.getFloat("scaleMix", 0.0f),
                obj.getFloat("limitTranslation", 25.0f),
                obj.getFloat("stepRate", 60.0f));
    }

    private static String escape(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    private static float clamp(float value, float min, float max) {
        if (!Float.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static float finite(float value) {
        return Float.isFinite(value) ? value : 0.0f;
    }
}
