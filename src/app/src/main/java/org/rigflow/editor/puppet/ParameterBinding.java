package org.rigflow.editor.puppet;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 1D/2D/3D tensor-product parameter matrix binding with extended linear extrapolation,
 * 4-corner auto-synthesis, and horizontal motion reflection.
 */
public final class ParameterBinding {
    public enum TargetKind {
        BONE,
        WARP_DEFORMER,
        SLOT_OPACITY,
        MESH_VERTICES,
        SLOT_DRAW_ORDER
    }

    public final String id;
    public final TargetKind targetKind;
    public final String targetId;
    public final List<String> paramIds;
    public final List<float[]> axisKnots;
    public final int warpCols;
    public final int warpRows;
    public boolean extendedInterpolation;
    /**
     * Name of the generator that computed the keyforms, or null for keyforms made by hand. Corner synthesis and
     * reflection leave generated keyforms alone: they would replace computed poses with sums of others.
     */
    public String generator;
    public final Map<String, KeyformPose> keyforms = new LinkedHashMap<>();

    public ParameterBinding(
            String id,
            TargetKind targetKind,
            String targetId,
            List<String> paramIds,
            List<float[]> axisKnots,
            int warpCols,
            int warpRows,
            boolean extendedInterpolation) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.targetKind = Objects.requireNonNull(targetKind, "targetKind must not be null");
        this.targetId = Objects.requireNonNull(targetId, "targetId must not be null");
        if (paramIds == null || paramIds.isEmpty() || paramIds.size() > 3) {
            throw new IllegalArgumentException("ParameterBinding supports 1 to 3 parameters");
        }
        if (axisKnots == null || axisKnots.size() != paramIds.size()) {
            throw new IllegalArgumentException("axisKnots size must match paramIds size");
        }
        this.paramIds = List.copyOf(paramIds);
        List<float[]> copiedKnots = new ArrayList<>(axisKnots.size());
        for (float[] arr : axisKnots) {
            if (arr == null || arr.length < 2) {
                throw new IllegalArgumentException("Each axis must have at least 2 knots");
            }
            float[] sorted = Arrays.copyOf(arr, arr.length);
            Arrays.sort(sorted);
            copiedKnots.add(sorted);
        }
        this.axisKnots = List.copyOf(copiedKnots);
        this.warpCols = warpCols;
        this.warpRows = warpRows;
        this.extendedInterpolation = extendedInterpolation;
    }

    /** The same binding on another target. */
    ParameterBinding withTarget(String newTargetId) {
        ParameterBinding b = new ParameterBinding(this.id, this.targetKind, newTargetId, this.paramIds, this.axisKnots,
                this.warpCols, this.warpRows, this.extendedInterpolation);
        b.generator = this.generator;
        b.keyforms.putAll(this.keyforms);
        return b;
    }

    public void setKeyform(KeyformPose pose, int... indices) {
        this.keyforms.put(makeKey(indices), pose != null ? pose : KeyformPose.IDENTITY);
    }

    public KeyformPose getKeyform(int... indices) {
        return this.keyforms.getOrDefault(makeKey(indices), KeyformPose.IDENTITY);
    }

    public KeyformPose evaluate(Map<String, Float> paramValues) {
        int dims = this.paramIds.size();
        int[] i0 = new int[dims];
        int[] i1 = new int[dims];
        float[] ts = new float[dims];
        for (int d = 0; d < dims; d++) {
            float[] knots = this.axisKnots.get(d);
            float v = paramValues != null ? paramValues.getOrDefault(this.paramIds.get(d), 0.0f) : 0.0f;
            Cell cell = locateCell(knots, v, this.extendedInterpolation);
            i0[d] = cell.i0;
            i1[d] = cell.i1;
            ts[d] = cell.t;
        }
        if (dims == 1) {
            return KeyformPose.lerp(getKeyform(i0[0]), getKeyform(i1[0]), ts[0]);
        }
        if (dims == 2) {
            KeyformPose p00 = getKeyform(i0[0], i0[1]);
            KeyformPose p10 = getKeyform(i1[0], i0[1]);
            KeyformPose p01 = getKeyform(i0[0], i1[1]);
            KeyformPose p11 = getKeyform(i1[0], i1[1]);
            KeyformPose low = KeyformPose.lerp(p00, p10, ts[0]);
            KeyformPose high = KeyformPose.lerp(p01, p11, ts[0]);
            return KeyformPose.lerp(low, high, ts[1]);
        }
        // 3D trilinear tensor product
        KeyformPose c000 = getKeyform(i0[0], i0[1], i0[2]);
        KeyformPose c100 = getKeyform(i1[0], i0[1], i0[2]);
        KeyformPose c010 = getKeyform(i0[0], i1[1], i0[2]);
        KeyformPose c110 = getKeyform(i1[0], i1[1], i0[2]);
        KeyformPose c001 = getKeyform(i0[0], i0[1], i1[2]);
        KeyformPose c101 = getKeyform(i1[0], i0[1], i1[2]);
        KeyformPose c011 = getKeyform(i0[0], i1[1], i1[2]);
        KeyformPose c111 = getKeyform(i1[0], i1[1], i1[2]);
        KeyformPose x00 = KeyformPose.lerp(c000, c100, ts[0]);
        KeyformPose x10 = KeyformPose.lerp(c010, c110, ts[0]);
        KeyformPose x01 = KeyformPose.lerp(c001, c101, ts[0]);
        KeyformPose x11 = KeyformPose.lerp(c011, c111, ts[0]);
        KeyformPose y0 = KeyformPose.lerp(x00, x10, ts[1]);
        KeyformPose y1 = KeyformPose.lerp(x01, x11, ts[1]);
        return KeyformPose.lerp(y0, y1, ts[2]);
    }

    /**
     * Synthesizes diagonal corner keyforms on a 2D binding from its center + cardinal axes
     * using additive superposition: {@code center + (cardinalX - center) + (cardinalY - center)}.
     */
    public int synthesizeFourCorners() {
        if (this.paramIds.size() != 2) {
            return 0;
        }
        float[] kx = this.axisKnots.get(0);
        float[] ky = this.axisKnots.get(1);
        if (kx.length < 3 || ky.length < 3) {
            return 0;
        }
        int cx = kx.length / 2;
        int cy = ky.length / 2;
        KeyformPose center = getKeyform(cx, cy);
        int count = 0;
        for (int ix = 0; ix < kx.length; ix++) {
            if (ix == cx) continue;
            KeyformPose dxPose = KeyformPose.sub(getKeyform(ix, cy), center);
            for (int iy = 0; iy < ky.length; iy++) {
                if (iy == cy) continue;
                KeyformPose dyPose = KeyformPose.sub(getKeyform(cx, iy), center);
                KeyformPose corner = KeyformPose.add(center, KeyformPose.add(dxPose, dyPose));
                setKeyform(corner, ix, iy);
                count++;
            }
        }
        return count;
    }

    /**
     * Mirrors all sculpted keyforms from the negative side of {@code axisIndex} onto the opposite side.
     */
    public int reflectMotionHorizontal(int axisIndex) {
        if (axisIndex < 0 || axisIndex >= this.paramIds.size()) {
            return 0;
        }
        float[] knots = this.axisKnots.get(axisIndex);
        if (knots.length < 3) {
            return 0;
        }
        int mid = knots.length / 2;
        int count = 0;
        Map<String, KeyformPose> additions = new LinkedHashMap<>();
        for (Map.Entry<String, KeyformPose> e : this.keyforms.entrySet()) {
            int[] idx = parseKey(e.getKey());
            if (axisIndex < idx.length && idx[axisIndex] < mid) {
                int[] mirroredIdx = Arrays.copyOf(idx, idx.length);
                mirroredIdx[axisIndex] = (knots.length - 1) - idx[axisIndex];
                additions.put(makeKey(mirroredIdx), e.getValue().mirrorHorizontal(this.warpCols, this.warpRows));
                count++;
            }
        }
        this.keyforms.putAll(additions);
        return count;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        appendJson(sb, this);
        return sb.toString();
    }

    public static ParameterBinding fromJson(String json) {
        return parseObject(new JsonReader().parse(json));
    }

    static void appendJson(StringBuilder sb, ParameterBinding b) {
        sb.append("{\"id\":\"").append(escape(b.id)).append('"')
                .append(",\"targetKind\":\"").append(b.targetKind.name()).append('"')
                .append(",\"targetId\":\"").append(escape(b.targetId)).append('"')
                .append(",\"warpCols\":").append(b.warpCols)
                .append(",\"warpRows\":").append(b.warpRows)
                .append(",\"extended\":").append(b.extendedInterpolation);
        if (b.generator != null) sb.append(",\"generator\":\"").append(escape(b.generator)).append('"');
        sb.append(",\"paramIds\":[");
        for (int i = 0; i < b.paramIds.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"').append(escape(b.paramIds.get(i))).append('"');
        }
        sb.append("],\"axisKnots\":[");
        for (int d = 0; d < b.axisKnots.size(); d++) {
            if (d > 0) sb.append(',');
            sb.append('[');
            float[] k = b.axisKnots.get(d);
            for (int i = 0; i < k.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(k[i]);
            }
            sb.append(']');
        }
        sb.append("],\"keyforms\":{");
        boolean first = true;
        for (Map.Entry<String, KeyformPose> e : b.keyforms.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            KeyformPose p = e.getValue();
            sb.append('"').append(escape(e.getKey())).append("\":{")
                    .append("\"dx\":").append(p.dx())
                    .append(",\"dy\":").append(p.dy())
                    .append(",\"dr\":").append(p.dRotation())
                    .append(",\"dsx\":").append(p.dScaleX())
                    .append(",\"dsy\":").append(p.dScaleY())
                    .append(",\"op\":").append(p.opacityDelta());
            if (p.warpDeltaControlPoints() != null) {
                sb.append(",\"wp\":[");
                for (int i = 0; i < p.warpDeltaControlPoints().length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(p.warpDeltaControlPoints()[i]);
                }
                sb.append(']');
            }
            sb.append('}');
        }
        sb.append("}}");
    }

    static ParameterBinding parseObject(JsonValue obj) {
        List<String> pIds = new ArrayList<>();
        for (JsonValue p = obj.get("paramIds").child; p != null; p = p.next) {
            pIds.add(p.asString());
        }
        List<float[]> knots = new ArrayList<>();
        for (JsonValue axis = obj.get("axisKnots").child; axis != null; axis = axis.next) {
            List<Float> vals = new ArrayList<>();
            for (JsonValue v = axis.child; v != null; v = v.next) {
                vals.add(v.asFloat());
            }
            float[] arr = new float[vals.size()];
            for (int i = 0; i < vals.size(); i++) arr[i] = vals.get(i);
            knots.add(arr);
        }
        ParameterBinding b = new ParameterBinding(
                obj.getString("id", ""),
                TargetKind.valueOf(obj.getString("targetKind", "BONE")),
                obj.getString("targetId", ""),
                pIds,
                knots,
                obj.getInt("warpCols", 0),
                obj.getInt("warpRows", 0),
                obj.getBoolean("extended", false));
        b.generator = obj.getString("generator", null);
        JsonValue kf = obj.get("keyforms");
        if (kf != null) {
            for (JsonValue entry = kf.child; entry != null; entry = entry.next) {
                float[] wp = null;
                JsonValue wpNode = entry.get("wp");
                if (wpNode != null && wpNode.isArray()) {
                    List<Float> tmp = new ArrayList<>();
                    for (JsonValue wv = wpNode.child; wv != null; wv = wv.next) tmp.add(wv.asFloat());
                    wp = new float[tmp.size()];
                    for (int i = 0; i < tmp.size(); i++) wp[i] = tmp.get(i);
                }
                b.keyforms.put(entry.name, new KeyformPose(
                        entry.getFloat("dx", 0.0f),
                        entry.getFloat("dy", 0.0f),
                        entry.getFloat("dr", 0.0f),
                        entry.getFloat("dsx", 0.0f),
                        entry.getFloat("dsy", 0.0f),
                        entry.getFloat("op", 0.0f),
                        wp));
            }
        }
        return b;
    }

    private static Cell locateCell(float[] knots, float value, boolean extended) {
        int last = knots.length - 1;
        if (value <= knots[0]) {
            float span = knots[1] - knots[0];
            float t = (extended && span > 1.0E-5f) ? (value - knots[0]) / span : 0.0f;
            return new Cell(0, 1, t);
        }
        if (value >= knots[last]) {
            float span = knots[last] - knots[last - 1];
            float t = (extended && span > 1.0E-5f) ? (value - knots[last - 1]) / span : 1.0f;
            return new Cell(last - 1, last, t);
        }
        for (int i = 0; i < last; i++) {
            if (value <= knots[i + 1]) {
                float span = knots[i + 1] - knots[i];
                float t = span > 1.0E-5f ? (value - knots[i]) / span : 0.0f;
                return new Cell(i, i + 1, t);
            }
        }
        return new Cell(last - 1, last, 1.0f);
    }

    private static String makeKey(int... indices) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < indices.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(indices[i]);
        }
        return sb.toString();
    }

    private static int[] parseKey(String key) {
        String[] parts = key.split(",");
        int[] idx = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            idx[i] = Integer.parseInt(parts[i].trim());
        }
        return idx;
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private record Cell(int i0, int i1, float t) {}
}
