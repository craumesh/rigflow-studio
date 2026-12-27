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
import java.util.function.Predicate;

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

    public static synchronized void removeBindings(Predicate<ParameterBinding> filter) {
        if (BINDINGS.removeIf(filter)) {
            notifyListeners();
        }
    }

    /** True when keyforms computed by a generator drive the target, for example a warp deformer's id. */
    public static synchronized boolean isGenerated(ParameterBinding.TargetKind kind, String targetId) {
        for (ParameterBinding b : BINDINGS) {
            if (b.generator != null && b.targetKind == kind && b.targetId.equals(targetId)) return true;
        }
        return false;
    }

    static synchronized void retargetBindings(ParameterBinding.TargetKind kind, Map<String, String> newIds, Predicate<ParameterBinding> filter) {
        BINDINGS.replaceAll(b -> b.targetKind == kind && newIds.containsKey(b.targetId) && filter.test(b)
                ? b.withTarget(newIds.get(b.targetId)) : b);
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
            if (b.generator == null) total += b.synthesizeFourCorners();
        }
        return total;
    }

    public static synchronized int reflectAllHorizontal() {
        int total = 0;
        for (ParameterBinding b : BINDINGS) {
            if (b.generator == null) total += b.reflectMotionHorizontal(0);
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

    /** The parameter values, and what the last evaluation left that is neither in bones, slots, nor warp deformers. */
    record Evaluated(Map<String, Float> values, Map<String, float[]> meshDeltas, Map<String, Float> drawOrderOffsets) {}

    static synchronized Evaluated evaluated() {
        return new Evaluated(new LinkedHashMap<>(PARAM_VALUES), new LinkedHashMap<>(ACTIVE_MESH_DELTAS),
                new LinkedHashMap<>(ACTIVE_DRAW_ORDER_OFFSETS));
    }

    static synchronized void restore(Evaluated state) {
        boolean valuesDiffer = !PARAM_VALUES.equals(state.values());
        PARAM_VALUES.clear();
        PARAM_VALUES.putAll(state.values());
        ACTIVE_MESH_DELTAS.clear();
        ACTIVE_MESH_DELTAS.putAll(state.meshDeltas());
        ACTIVE_DRAW_ORDER_OFFSETS.clear();
        ACTIVE_DRAW_ORDER_OFFSETS.putAll(state.drawOrderOffsets());
        if (valuesDiffer) notifyListeners();
    }

    /**
     * Evaluates all bindings and applies deltas onto runtime bones, slots, mesh vertices, draw-order, and warp deformers.
     * The deltas of bindings with the same target add up.
     */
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
            String owner = skeletonOfTilt(b);
            if (owner != null && skeleton != null && !owner.equals(skeleton.name)) continue;
            KeyformPose pose = b.evaluate(values);
            switch (b.targetKind) {
                case WARP_DEFORMER -> addWarpDeltas(warpAccum, b, pose);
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
        bendWarps(warpAccum);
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

    /**
     * Puts generated warp deformers, which are saved bent the way they were last shown, in the pose of the current
     * parameter values. Warp deformers shaped by hand keep their saved shape until a parameter moves.
     */
    public static synchronized void evaluateGeneratedWarps() {
        Map<String, float[]> warpAccum = new LinkedHashMap<>();
        for (ParameterBinding b : BINDINGS) {
            if (b.targetKind == ParameterBinding.TargetKind.WARP_DEFORMER && isGenerated(b.targetKind, b.targetId)) {
                addWarpDeltas(warpAccum, b, b.evaluate(PARAM_VALUES));
            }
        }
        bendWarps(warpAccum);
    }

    /** Adds what a binding does to its warp deformer to what the others do to it. */
    private static void addWarpDeltas(Map<String, float[]> sums, ParameterBinding b, KeyformPose pose) {
        WarpDeformer d = WarpDeformerManager.get(b.targetId);
        float[] deltas = pose.warpDeltaControlPoints();
        if (d == null || deltas == null) {
            return;
        }
        float[] sum = sums.computeIfAbsent(b.targetId, k -> new float[d.controlPoints.length]);
        int len = Math.min(sum.length, deltas.length);
        for (int i = 0; i < len; i++) {
            sum[i] += deltas[i];
        }
    }

    private static void bendWarps(Map<String, float[]> sums) {
        for (Map.Entry<String, float[]> e : sums.entrySet()) {
            WarpDeformer d = WarpDeformerManager.get(e.getKey());
            d.resetToRest();
            float[] sum = e.getValue();
            for (int i = 0; i < sum.length; i++) {
                d.controlPoints[i] += sum[i];
            }
        }
    }

    /**
     * Name of the skeleton whose head a binding tilts, or null for other bindings. Bindings refer to bones by name
     * only, and two skeletons may use the same one; the face warp, whose id is part of the binding's, knows its skeleton.
     */
    static String skeletonOfTilt(ParameterBinding b) {
        String suffix = HeadTurnRigBuilder.TILT_SUFFIX;
        if (!HeadTurnRigBuilder.GENERATOR.equals(b.generator) || b.targetKind != ParameterBinding.TargetKind.BONE
                || !b.id.endsWith(suffix)) return null;
        WarpDeformer face = WarpDeformerManager.get(b.id.substring(0, b.id.length() - suffix.length()));
        return face == null ? null : face.skeletonName;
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
                ParameterBinding parsed = ParameterBinding.parseObject(b);
                // All bindings of a target add up, so one that is there already must not come in a second time.
                if (!parsed.id.isBlank()) BINDINGS.removeIf(old -> old.id.equals(parsed.id));
                BINDINGS.add(parsed);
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
