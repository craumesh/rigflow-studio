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

    /** Evaluates all bindings and applies deltas onto runtime bones, slots, and warp deformers. */
    public static synchronized void evaluateAndApply(SkeletonModel skeleton) {
        if (BINDINGS.isEmpty()) {
            return;
        }
        Map<String, Float> values = new LinkedHashMap<>(PARAM_VALUES);
        EXPRESSIONS.applyToParameters(values);
        for (ParameterBinding b : BINDINGS) {
            KeyformPose pose = b.evaluate(values);
            switch (b.targetKind) {
                case WARP_DEFORMER -> applyToWarp(b, pose);
                case BONE -> {
                    if (skeleton != null) {
                        BoneModel bm = skeleton.findBone(b.targetId);
                        if (bm != null) {
                            bm.animateX = bm.setupX + pose.dx();
                            bm.animateY = bm.setupY + pose.dy();
                            bm.animateRotation = bm.setupRotation + pose.dRotation();
                            bm.animateScaleX = bm.setupScaleX + pose.dScaleX();
                            bm.animateScaleY = bm.setupScaleY + pose.dScaleY();
                        }
                    }
                }
                case SLOT_OPACITY -> {
                    if (skeleton != null) {
                        SlotModel sm = skeleton.findSlot(b.targetId);
                        if (sm != null) {
                            sm.animateColor.a = Math.max(0.0f, Math.min(1.0f, sm.setupColor.a + pose.opacityDelta()));
                        }
                    }
                }
            }
        }
    }

    /**
     * Puts generated warp deformers, which are saved bent the way they were last shown, in the pose of the current
     * parameter values. Warp deformers shaped by hand keep their saved shape until a parameter moves.
     */
    public static synchronized void evaluateGeneratedWarps() {
        for (ParameterBinding b : BINDINGS) {
            if (b.generator != null && b.targetKind == ParameterBinding.TargetKind.WARP_DEFORMER) {
                applyToWarp(b, b.evaluate(PARAM_VALUES));
            }
        }
    }

    private static void applyToWarp(ParameterBinding b, KeyformPose pose) {
        WarpDeformer d = WarpDeformerManager.get(b.targetId);
        if (d != null && pose.warpDeltaControlPoints() != null) {
            d.resetToRest();
            int len = Math.min(d.controlPoints.length, pose.warpDeltaControlPoints().length);
            for (int i = 0; i < len; i++) {
                d.controlPoints[i] += pose.warpDeltaControlPoints()[i];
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
