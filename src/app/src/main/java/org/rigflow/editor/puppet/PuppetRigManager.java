package org.rigflow.editor.puppet;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe sidecar manager orchestrating VTuber/2.5D puppet parameters, 1D/2D/3D bindings,
 * expression crossfades, palette swap profiles, and deterministic auto-breath/blink drivers.
 */
public final class PuppetRigManager {
    private static final Map<String, PuppetParameter> PARAMETERS = new LinkedHashMap<>();
    private static final Map<String, Float> PARAM_VALUES = new LinkedHashMap<>();
    private static final List<ParameterBinding> BINDINGS = new ArrayList<>();
    private static final Map<String, float[]> ACTIVE_MESH_DELTAS = new LinkedHashMap<>();
    private static final Map<String, Float> ACTIVE_DRAW_ORDER_OFFSETS = new LinkedHashMap<>();
    private static final Map<String, PaletteSwapProfile> PALETTES = new LinkedHashMap<>();
    private static final ExpressionController EXPRESSIONS = new ExpressionController();
    private static final ProceduralPuppetDriver DRIVER = new ProceduralPuppetDriver();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private PuppetRigManager() {
    }

    public static synchronized void initializeStandardVtuberRig() {
        for (PuppetParameter p : PuppetParameter.standardVtuberSet()) {
            PARAMETERS.put(p.id(), p);
            PARAM_VALUES.putIfAbsent(p.id(), p.defaultValue());
        }
        notifyListeners();
    }

    public static synchronized void registerParameter(PuppetParameter param) {
        if (param == null) {
            return;
        }
        PARAMETERS.put(param.id(), param);
        PARAM_VALUES.putIfAbsent(param.id(), param.defaultValue());
        notifyListeners();
    }

    public static synchronized PuppetParameter getParameter(String id) {
        return id == null ? null : PARAMETERS.get(id);
    }

    public static synchronized List<PuppetParameter> allParameters() {
        return new ArrayList<>(PARAMETERS.values());
    }

    public static synchronized float getParameterValue(String id) {
        return PARAM_VALUES.getOrDefault(id, 0.0f);
    }

    public static synchronized void setParameterValue(String id, float value) {
        PuppetParameter p = PARAMETERS.get(id);
        float next = p != null ? p.clampOrWrap(value) : value;
        PARAM_VALUES.put(id, next);
        notifyListeners();
    }

    public static synchronized Map<String, Float> snapshotValues() {
        return new LinkedHashMap<>(PARAM_VALUES);
    }

    public static synchronized void resetAllToDefault() {
        for (PuppetParameter p : PARAMETERS.values()) {
            PARAM_VALUES.put(p.id(), p.defaultValue());
        }
        notifyListeners();
    }

    public static synchronized void addBinding(ParameterBinding binding) {
        if (binding == null) {
            return;
        }
        BINDINGS.removeIf(b -> b.id.equals(binding.id));
        BINDINGS.add(binding);
        notifyListeners();
    }

    public static synchronized List<ParameterBinding> allBindings() {
        return new ArrayList<>(BINDINGS);
    }

    public static ExpressionController expressions() {
        return EXPRESSIONS;
    }

    public static ProceduralPuppetDriver driver() {
        return DRIVER;
    }

    public static synchronized void addPalette(PaletteSwapProfile palette) {
        if (palette != null) {
            PALETTES.put(palette.id(), palette);
        }
    }

    public static synchronized List<PaletteSwapProfile> allPalettes() {
        return new ArrayList<>(PALETTES.values());
    }

    public static synchronized void step(float deltaSeconds) {
        DRIVER.step(deltaSeconds, PARAM_VALUES);
        EXPRESSIONS.step(deltaSeconds);
        EXPRESSIONS.applyToParameters(PARAM_VALUES);
    }

    public static synchronized int synthesizeAllCorners() {
        int total = 0;
        for (ParameterBinding b : BINDINGS) {
            total += b.synthesizeFourCorners();
        }
        return total;
    }

    public static synchronized int reflectAllHorizontal() {
        int total = 0;
        for (ParameterBinding b : BINDINGS) {
            total += b.reflectMotionHorizontal(0);
        }
        return total;
    }

    /** Returns active per-vertex rest-space XY deltas evaluated for {@code slotName}, or {@code null} if none. */
    public static synchronized float[] getMeshVertexDeltas(String slotName) {
        return slotName == null ? null : ACTIVE_MESH_DELTAS.get(slotName);
    }

    /** Returns active dynamic draw-order offset evaluated for {@code slotName} (0.0 at rest). */
    public static synchronized float getSlotDrawOrderOffset(String slotName) {
        return slotName == null ? 0.0f : ACTIVE_DRAW_ORDER_OFFSETS.getOrDefault(slotName, 0.0f);
    }

    /** Evaluates all bindings and applies deltas onto runtime bones, slots, mesh vertices, draw-order, and warp deformers. */
    public static synchronized void evaluateAndApply(SkeletonModel skeleton) {
        ACTIVE_MESH_DELTAS.clear();
        ACTIVE_DRAW_ORDER_OFFSETS.clear();
        if (BINDINGS.isEmpty()) {
            return;
        }
        Map<String, Float> values = new LinkedHashMap<>(PARAM_VALUES);
        EXPRESSIONS.applyToParameters(values);
        Map<String, float[]> boneAccum = new LinkedHashMap<>();
        Map<String, Float> slotOpacityAccum = new LinkedHashMap<>();
        Map<String, float[]> warpAccum = new LinkedHashMap<>();
        Map<String, float[]> meshAccum = new LinkedHashMap<>();
        Map<String, Float> drawOrderAccum = new LinkedHashMap<>();
        for (ParameterBinding b : BINDINGS) {
            KeyformPose pose = b.evaluate(values);
            switch (b.targetKind) {
                case WARP_DEFORMER -> {
                    WarpDeformer d = WarpDeformerManager.get(b.targetId);
                    if (d != null && pose.warpDeltaControlPoints() != null) {
                        float[] acc = warpAccum.computeIfAbsent(b.targetId, k -> new float[d.controlPoints.length]);
                        int len = Math.min(acc.length, pose.warpDeltaControlPoints().length);
                        for (int i = 0; i < len; i++) {
                            acc[i] += pose.warpDeltaControlPoints()[i];
                        }
                    }
                }
                case MESH_VERTICES -> {
                    float[] vd = pose.warpDeltaControlPoints();
                    if (vd != null && vd.length >= 2) {
                        float[] acc = meshAccum.computeIfAbsent(b.targetId, k -> new float[vd.length]);
                        if (acc.length < vd.length) {
                            acc = java.util.Arrays.copyOf(acc, vd.length);
                            meshAccum.put(b.targetId, acc);
                        }
                        for (int i = 0; i < vd.length; i++) {
                            acc[i] += vd[i];
                        }
                    }
                }
                case SLOT_DRAW_ORDER -> {
                    drawOrderAccum.merge(b.targetId, pose.dx(), Float::sum);
                }
                case BONE -> {
                    float[] acc = boneAccum.computeIfAbsent(b.targetId, k -> new float[5]);
                    acc[0] += pose.dx();
                    acc[1] += pose.dy();
                    acc[2] += pose.dRotation();
                    acc[3] += pose.dScaleX();
                    acc[4] += pose.dScaleY();
                }
                case SLOT_OPACITY -> {
                    slotOpacityAccum.merge(b.targetId, pose.opacityDelta(), Float::sum);
                }
            }
        }
        ACTIVE_MESH_DELTAS.putAll(meshAccum);
        ACTIVE_DRAW_ORDER_OFFSETS.putAll(drawOrderAccum);
        for (Map.Entry<String, float[]> e : warpAccum.entrySet()) {
            WarpDeformer d = WarpDeformerManager.get(e.getKey());
            if (d != null) {
                d.resetToRest();
                float[] acc = e.getValue();
                int len = Math.min(d.controlPoints.length, acc.length);
                for (int i = 0; i < len; i++) {
                    d.controlPoints[i] += acc[i];
                }
            }
        }
        if (skeleton != null) {
            for (Map.Entry<String, float[]> e : boneAccum.entrySet()) {
                BoneModel bm = skeleton.findBone(e.getKey());
                if (bm != null) {
                    float[] acc = e.getValue();
                    bm.animateX = bm.setupX + acc[0];
                    bm.animateY = bm.setupY + acc[1];
                    bm.animateRotation = bm.setupRotation + acc[2];
                    bm.animateScaleX = bm.setupScaleX + acc[3];
                    bm.animateScaleY = bm.setupScaleY + acc[4];
                }
            }
            for (Map.Entry<String, Float> e : slotOpacityAccum.entrySet()) {
                SlotModel sm = skeleton.findSlot(e.getKey());
                if (sm != null) {
                    sm.animateColor.a = Math.max(0.0f, Math.min(1.0f, sm.setupColor.a + e.getValue()));
                }
            }
        }
    }

    public static synchronized String exportJson() {
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"parameters\":[");
        int pi = 0;
        for (PuppetParameter p : PARAMETERS.values()) {
            if (pi++ > 0) sb.append(',');
            sb.append("{\"id\":\"").append(escape(p.id())).append('"')
                    .append(",\"displayName\":\"").append(escape(p.displayName())).append('"')
                    .append(",\"group\":\"").append(escape(p.group())).append('"')
                    .append(",\"min\":").append(p.min())
                    .append(",\"default\":").append(p.defaultValue())
                    .append(",\"max\":").append(p.max())
                    .append(",\"repeat\":").append(p.repeat())
                    .append('}');
        }
        sb.append("],\"bindings\":[");
        for (int i = 0; i < BINDINGS.size(); i++) {
            if (i > 0) sb.append(',');
            ParameterBinding.appendJson(sb, BINDINGS.get(i));
        }
        sb.append("]}");
        return sb.toString();
    }

    public static synchronized int importJson(String json) {
        JsonValue root = new JsonReader().parse(json);
        int count = 0;
        JsonValue params = root.get("parameters");
        if (params != null && params.isArray()) {
            for (JsonValue p = params.child; p != null; p = p.next) {
                PuppetParameter pp = new PuppetParameter(
                        p.getString("id", ""),
                        p.getString("displayName", ""),
                        p.getString("group", "General"),
                        p.getFloat("min", -1.0f),
                        p.getFloat("default", 0.0f),
                        p.getFloat("max", 1.0f),
                        p.getBoolean("repeat", false));
                PARAMETERS.put(pp.id(), pp);
                PARAM_VALUES.putIfAbsent(pp.id(), pp.defaultValue());
                count++;
            }
        }
        JsonValue bindings = root.get("bindings");
        if (bindings != null && bindings.isArray()) {
            for (JsonValue b = bindings.child; b != null; b = b.next) {
                BINDINGS.add(ParameterBinding.parseObject(b));
                count++;
            }
        }
        if (count > 0) {
            notifyListeners();
        }
        return count;
    }

    public static synchronized void clear() {
        PARAMETERS.clear();
        PARAM_VALUES.clear();
        BINDINGS.clear();
        ACTIVE_MESH_DELTAS.clear();
        ACTIVE_DRAW_ORDER_OFFSETS.clear();
        PALETTES.clear();
        EXPRESSIONS.clear();
        DRIVER.enabled = false;
        DRIVER.reset();
        notifyListeners();
    }

    public static synchronized void addListener(Runnable r) {
        if (r != null && !LISTENERS.contains(r)) {
            LISTENERS.add(r);
        }
    }

    public static synchronized void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }

    private static void notifyListeners() {
        List<Runnable> snap;
        synchronized (PuppetRigManager.class) {
            snap = new ArrayList<>(LISTENERS);
        }
        for (Runnable r : snap) {
            r.run();
        }
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
