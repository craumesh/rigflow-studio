package com.ownProject.rigflow.editor.live;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Keyframable 2D stage camera rig with zoom, roll, deterministic camera shake impulses,
 * Z-depth parallax offset calculation, and JSON round-trip.
 */
public final class StageCameraRig {
    public record CameraKeyframe(float timeSec, float x, float y, float zoom, float rotationDeg) {
        public CameraKeyframe {
            timeSec = Math.max(0.0f, Float.isFinite(timeSec) ? timeSec : 0.0f);
            x = Float.isFinite(x) ? x : 0.0f;
            y = Float.isFinite(y) ? y : 0.0f;
            zoom = Math.max(0.05f, Float.isFinite(zoom) ? zoom : 1.0f);
            rotationDeg = Float.isFinite(rotationDeg) ? rotationDeg : 0.0f;
        }
    }

    public record CameraSample(float x, float y, float zoom, float rotationDeg) {}

    public record ParallaxOffset(float offsetX, float offsetY) {}

    private final List<CameraKeyframe> keyframes = new ArrayList<>();
    private float shakeIntensity;
    private float shakeDecay = 4.0f;
    private float shakeTime;

    public float currentX;
    public float currentY;
    public float currentZoom = 1.0f;
    public float currentRotationDeg;

    public void setKeyframe(CameraKeyframe keyframe) {
        if (keyframe == null) {
            return;
        }
        this.keyframes.removeIf(k -> Math.abs(k.timeSec() - keyframe.timeSec()) <= 1.0E-4f);
        this.keyframes.add(keyframe);
        this.keyframes.sort(Comparator.comparingDouble(CameraKeyframe::timeSec));
    }

    public List<CameraKeyframe> keyframes() {
        return new ArrayList<>(this.keyframes);
    }

    public void clearKeyframes() {
        this.keyframes.clear();
    }

    public void triggerShake(float intensity, float decayPerSec) {
        this.shakeIntensity = Math.max(0.0f, Float.isFinite(intensity) ? intensity : 0.0f);
        this.shakeDecay = Math.max(0.1f, Float.isFinite(decayPerSec) ? decayPerSec : 4.0f);
    }

    public float currentShakeIntensity() {
        return this.shakeIntensity;
    }

    public void stepShake(float dt) {
        float clampedDt = Math.max(0.0f, Float.isFinite(dt) ? dt : 0.0f);
        this.shakeTime += clampedDt;
        if (this.shakeIntensity > 0.0f) {
            this.shakeIntensity *= (float) Math.exp(-this.shakeDecay * clampedDt);
            if (this.shakeIntensity < 1.0E-3f) {
                this.shakeIntensity = 0.0f;
            }
        }
    }

    public CameraSample evaluateAt(float timeSec) {
        CameraSample base;
        if (this.keyframes.isEmpty()) {
            base = new CameraSample(this.currentX, this.currentY, this.currentZoom, this.currentRotationDeg);
        } else if (timeSec <= this.keyframes.get(0).timeSec()) {
            CameraKeyframe k = this.keyframes.get(0);
            base = new CameraSample(k.x(), k.y(), k.zoom(), k.rotationDeg());
        } else if (timeSec >= this.keyframes.get(this.keyframes.size() - 1).timeSec()) {
            CameraKeyframe k = this.keyframes.get(this.keyframes.size() - 1);
            base = new CameraSample(k.x(), k.y(), k.zoom(), k.rotationDeg());
        } else {
            CameraKeyframe lo = this.keyframes.get(0);
            CameraKeyframe hi = this.keyframes.get(1);
            for (int i = 0; i < this.keyframes.size() - 1; i++) {
                CameraKeyframe a = this.keyframes.get(i);
                CameraKeyframe b = this.keyframes.get(i + 1);
                if (timeSec >= a.timeSec() && timeSec <= b.timeSec()) {
                    lo = a;
                    hi = b;
                    break;
                }
            }
            float span = Math.max(1.0E-5f, hi.timeSec() - lo.timeSec());
            float t = Math.max(0.0f, Math.min(1.0f, (timeSec - lo.timeSec()) / span));
            float smooth = t * t * (3.0f - 2.0f * t);
            base = new CameraSample(
                    lerp(lo.x(), hi.x(), smooth),
                    lerp(lo.y(), hi.y(), smooth),
                    lerp(lo.zoom(), hi.zoom(), smooth),
                    lerp(lo.rotationDeg(), hi.rotationDeg(), smooth));
        }

        float sx = 0.0f;
        float sy = 0.0f;
        if (this.shakeIntensity > 0.0f) {
            sx = (float) Math.sin(this.shakeTime * 57.0f) * this.shakeIntensity;
            sy = (float) Math.cos(this.shakeTime * 43.0f) * this.shakeIntensity * 0.75f;
        }
        return new CameraSample(base.x() + sx, base.y() + sy, base.zoom(), base.rotationDeg());
    }

    /**
     * Computes 2D parallax displacement for a layer at normalized Z depth.
     * z=0 sits at focal plane (factor 1.0), z>0 moves slower (background), z<0 moves faster (foreground).
     */
    public static ParallaxOffset computeParallaxOffset(float layerDepthZ, float camX, float camY) {
        float depth = Float.isFinite(layerDepthZ) ? layerDepthZ : 0.0f;
        float factor = 1.0f / Math.max(0.15f, 1.0f + depth);
        float shift = factor - 1.0f;
        return new ParallaxOffset(-camX * shift, -camY * shift);
    }

    public void reset() {
        this.currentX = 0.0f;
        this.currentY = 0.0f;
        this.currentZoom = 1.0f;
        this.currentRotationDeg = 0.0f;
        this.shakeIntensity = 0.0f;
        this.shakeTime = 0.0f;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(160);
        sb.append("{\"x\":").append(this.currentX)
                .append(",\"y\":").append(this.currentY)
                .append(",\"zoom\":").append(this.currentZoom)
                .append(",\"rotation\":").append(this.currentRotationDeg)
                .append(",\"keyframes\":[");
        for (int i = 0; i < this.keyframes.size(); i++) {
            if (i > 0) sb.append(',');
            CameraKeyframe k = this.keyframes.get(i);
            sb.append("{\"t\":").append(k.timeSec())
                    .append(",\"x\":").append(k.x())
                    .append(",\"y\":").append(k.y())
                    .append(",\"zoom\":").append(k.zoom())
                    .append(",\"rot\":").append(k.rotationDeg()).append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    public static StageCameraRig fromJson(String json) {
        StageCameraRig rig = new StageCameraRig();
        JsonValue root = new JsonReader().parse(json);
        rig.currentX = root.getFloat("x", 0.0f);
        rig.currentY = root.getFloat("y", 0.0f);
        rig.currentZoom = Math.max(0.05f, root.getFloat("zoom", 1.0f));
        rig.currentRotationDeg = root.getFloat("rotation", 0.0f);
        JsonValue kfs = root.get("keyframes");
        if (kfs != null && kfs.isArray()) {
            for (JsonValue kn = kfs.child; kn != null; kn = kn.next) {
                rig.setKeyframe(new CameraKeyframe(
                        kn.getFloat("t", 0.0f),
                        kn.getFloat("x", 0.0f),
                        kn.getFloat("y", 0.0f),
                        kn.getFloat("zoom", 1.0f),
                        kn.getFloat("rot", 0.0f)));
            }
        }
        return rig;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
