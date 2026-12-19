package com.ownProject.rigflow.editor.autorig;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Curve-driven key engine mapping a source bone property or puppet parameter
 * to a target bone transform property via piecewise linear/smoothstep control points,
 * with full JSON round-trip.
 */
public final class DrivenKeyEngine {
    public enum Property {
        ROTATION,
        TRANSLATE_X,
        TRANSLATE_Y,
        SCALE_X,
        SCALE_Y
    }

    public record CurvePoint(float input, float output) {}

    public record DrivenKeyRule(
            String id,
            String sourceName,
            Property sourceProperty,
            boolean sourceIsPuppetParam,
            String targetBoneName,
            Property targetProperty,
            boolean smoothstep,
            boolean additive,
            List<CurvePoint> curve) {
        public DrivenKeyRule {
            Objects.requireNonNull(id, "id must not be null");
            sourceName = sourceName == null ? "" : sourceName;
            sourceProperty = sourceProperty == null ? Property.ROTATION : sourceProperty;
            targetBoneName = targetBoneName == null ? "" : targetBoneName;
            targetProperty = targetProperty == null ? Property.TRANSLATE_Y : targetProperty;
            List<CurvePoint> sorted = new ArrayList<>(curve == null ? List.of() : curve);
            sorted.sort(Comparator.comparingDouble(CurvePoint::input));
            curve = List.copyOf(sorted);
        }

        public float evaluate(float input) {
            if (this.curve.isEmpty()) return 0.0f;
            if (input <= this.curve.get(0).input()) return this.curve.get(0).output();
            CurvePoint last = this.curve.get(this.curve.size() - 1);
            if (input >= last.input()) return last.output();
            for (int i = 0; i < this.curve.size() - 1; i++) {
                CurvePoint a = this.curve.get(i);
                CurvePoint b = this.curve.get(i + 1);
                if (input >= a.input() && input <= b.input()) {
                    float span = Math.max(1.0E-5f, b.input() - a.input());
                    float t = Math.max(0.0f, Math.min(1.0f, (input - a.input()) / span));
                    if (this.smoothstep) t = t * t * (3.0f - 2.0f * t);
                    return a.output() + (b.output() - a.output()) * t;
                }
            }
            return last.output();
        }
    }

    private final Map<String, DrivenKeyRule> rules = new LinkedHashMap<>();

    public void addOrUpdate(DrivenKeyRule rule) {
        if (rule != null) this.rules.put(rule.id(), rule);
    }

    public boolean remove(String id) {
        return id != null && this.rules.remove(id) != null;
    }

    public List<DrivenKeyRule> all() {
        return new ArrayList<>(this.rules.values());
    }

    public void clear() {
        this.rules.clear();
    }

    public int applyToSkeleton(SkeletonModel skeleton) {
        if (skeleton == null || skeleton.bones == null || this.rules.isEmpty()) return 0;
        Map<String, BoneModel> bones = new LinkedHashMap<>();
        for (BoneModel b : skeleton.bones) {
            if (b != null && b.name != null) bones.put(b.name, b);
        }
        int applied = 0;
        for (DrivenKeyRule r : this.rules.values()) {
            BoneModel target = bones.get(r.targetBoneName());
            if (target == null) continue;
            float srcVal;
            if (r.sourceIsPuppetParam()) {
                srcVal = PuppetRigManager.getParameterValue(r.sourceName());
            } else {
                BoneModel srcBone = bones.get(r.sourceName());
                if (srcBone == null) continue;
                srcVal = readBoneProp(srcBone, r.sourceProperty());
            }
            float outVal = r.evaluate(srcVal);
            writeBoneProp(target, r.targetProperty(), outVal, r.additive());
            applied++;
        }
        return applied;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"rules\":[");
        int ri = 0;
        for (DrivenKeyRule r : this.rules.values()) {
            if (ri++ > 0) sb.append(',');
            sb.append("{\"id\":\"").append(esc(r.id()))
                    .append("\",\"src\":\"").append(esc(r.sourceName()))
                    .append("\",\"srcProp\":\"").append(r.sourceProperty().name())
                    .append("\",\"srcParam\":").append(r.sourceIsPuppetParam())
                    .append(",\"dst\":\"").append(esc(r.targetBoneName()))
                    .append("\",\"dstProp\":\"").append(r.targetProperty().name())
                    .append("\",\"smooth\":").append(r.smoothstep())
                    .append(",\"add\":").append(r.additive())
                    .append(",\"curve\":[");
            for (int i = 0; i < r.curve().size(); i++) {
                if (i > 0) sb.append(',');
                CurvePoint pt = r.curve().get(i);
                sb.append('[').append(pt.input()).append(',').append(pt.output()).append(']');
            }
            sb.append("]}");
        }
        sb.append("]}");
        return sb.toString();
    }

    public static DrivenKeyEngine fromJson(String json) {
        DrivenKeyEngine engine = new DrivenKeyEngine();
        JsonValue root = new JsonReader().parse(json);
        JsonValue arr = root.get("rules");
        if (arr != null && arr.isArray()) {
            for (JsonValue rn = arr.child; rn != null; rn = rn.next) {
                List<CurvePoint> pts = new ArrayList<>();
                JsonValue curve = rn.get("curve");
                if (curve != null && curve.isArray()) {
                    for (JsonValue p = curve.child; p != null; p = p.next) {
                        if (p.isArray() && p.size >= 2) {
                            pts.add(new CurvePoint(p.getFloat(0), p.getFloat(1)));
                        }
                    }
                }
                engine.addOrUpdate(new DrivenKeyRule(
                        rn.getString("id", ""),
                        rn.getString("src", ""),
                        Property.valueOf(rn.getString("srcProp", "ROTATION")),
                        rn.getBoolean("srcParam", false),
                        rn.getString("dst", ""),
                        Property.valueOf(rn.getString("dstProp", "TRANSLATE_Y")),
                        rn.getBoolean("smooth", true),
                        rn.getBoolean("add", true),
                        pts));
            }
        }
        return engine;
    }

    private static float readBoneProp(BoneModel b, Property prop) {
        return switch (prop) {
            case ROTATION -> b.animateRotation;
            case TRANSLATE_X -> b.animateX;
            case TRANSLATE_Y -> b.animateY;
            case SCALE_X -> b.animateScaleX;
            case SCALE_Y -> b.animateScaleY;
        };
    }

    private static void writeBoneProp(BoneModel b, Property prop, float val, boolean additive) {
        switch (prop) {
            case ROTATION -> b.animateRotation = additive ? b.setupRotation + val : val;
            case TRANSLATE_X -> b.animateX = additive ? b.setupX + val : val;
            case TRANSLATE_Y -> b.animateY = additive ? b.setupY + val : val;
            case SCALE_X -> b.animateScaleX = additive ? b.setupScaleX * val : val;
            case SCALE_Y -> b.animateScaleY = additive ? b.setupScaleY * val : val;
        }
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
