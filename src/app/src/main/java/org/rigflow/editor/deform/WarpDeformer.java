package org.rigflow.editor.deform;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Hierarchical M×N Free-Form Warp Deformer supporting piecewise Bilinear and separable
 * Catmull-Rom Bicubic interpolation with smooth tangent extrapolation outside {@code [0,1]^2}.
 */
public final class WarpDeformer {
    public enum InterpolationMode {
        BILINEAR,
        CATMULL_ROM_BICUBIC
    }

    public final String id;
    public String name;
    public String skeletonName;
    public String parentDeformerId;
    public int cols;
    public int rows;
    public float restX;
    public float restY;
    public float restWidth;
    public float restHeight;
    public float[] controlPoints; // row-major: (row * cols + col) * 2
    public InterpolationMode mode = InterpolationMode.CATMULL_ROM_BICUBIC;
    public final List<String> targetSlotNames = new ArrayList<>();
    public boolean enabled = true;
    public float mix = 1.0f;
    /** Name of the bone that carries the lattice along, or null for a lattice that stays put in the world. */
    public String anchorBone;
    /** World matrix {@code {a, b, c, d, x, y}} of the anchor bone in the pose the lattice was laid out in. */
    public float[] anchorRest;
    /**
     * What a file of an earlier version says about the anchor, until {@link WarpAnchors} has turned it into the fields
     * above: a bone name, or an empty string for a lattice that goes along with its slots. Null for all others.
     */
    String unresolvedAnchor;

    public WarpDeformer(String id, String name, String skeletonName, int cols, int rows,
            float restX, float restY, float restWidth, float restHeight) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = (name == null || name.isBlank()) ? "Warp Deformer" : name.trim();
        this.skeletonName = skeletonName == null ? "" : skeletonName;
        this.cols = Math.max(2, cols);
        this.rows = Math.max(2, rows);
        this.restX = restX;
        this.restY = restY;
        this.restWidth = Math.max(1.0E-3f, restWidth);
        this.restHeight = Math.max(1.0E-3f, restHeight);
        this.controlPoints = new float[this.cols * this.rows * 2];
        this.resetToRest();
    }

    public static WarpDeformer createUniform(String id, String name, String skeletonName,
            int cols, int rows, float x, float y, float width, float height, List<String> targetSlots) {
        WarpDeformer d = new WarpDeformer(id, name, skeletonName, cols, rows, x, y, width, height);
        if (targetSlots != null) {
            for (String s : targetSlots) {
                if (s != null && !s.isBlank()) {
                    d.targetSlotNames.add(s);
                }
            }
        }
        return d;
    }

    /** Lets a bone carry the lattice; {@code restWorld} is the bone's {@code {a, b, c, d, x, y}} at rest. */
    public void setAnchor(String bone, float[] restWorld) {
        if (bone == null || restWorld == null || restWorld.length != 6
                || Math.abs(restWorld[0] * restWorld[3] - restWorld[1] * restWorld[2]) < 1.0E-9f) {
            throw new IllegalArgumentException("The anchor needs a bone and its invertible world matrix");
        }
        this.anchorBone = bone;
        this.anchorRest = restWorld.clone();
        this.unresolvedAnchor = null;
    }

    public void resetToRest() {
        for (int r = 0; r < this.rows; r++) {
            float v = (float) r / (this.rows - 1);
            float y = this.restY + v * this.restHeight;
            for (int c = 0; c < this.cols; c++) {
                float u = (float) c / (this.cols - 1);
                float x = this.restX + u * this.restWidth;
                int idx = (r * this.cols + c) * 2;
                this.controlPoints[idx] = x;
                this.controlPoints[idx + 1] = y;
            }
        }
    }

    public float getControlPointX(int col, int row) {
        int c = Math.max(0, Math.min(this.cols - 1, col));
        int r = Math.max(0, Math.min(this.rows - 1, row));
        return this.controlPoints[(r * this.cols + c) * 2];
    }

    public float getControlPointY(int col, int row) {
        int c = Math.max(0, Math.min(this.cols - 1, col));
        int r = Math.max(0, Math.min(this.rows - 1, row));
        return this.controlPoints[(r * this.cols + c) * 2 + 1];
    }

    public void setControlPoint(int col, int row, float x, float y) {
        if (col < 0 || col >= this.cols || row < 0 || row >= this.rows) {
            return;
        }
        int idx = (row * this.cols + col) * 2;
        this.controlPoints[idx] = Float.isFinite(x) ? x : this.controlPoints[idx];
        this.controlPoints[idx + 1] = Float.isFinite(y) ? y : this.controlPoints[idx + 1];
    }

    public void evaluate(float u, float v, Vector2 out) {
        float clampedU = Math.max(0.0f, Math.min(1.0f, u));
        float clampedV = Math.max(0.0f, Math.min(1.0f, v));
        float bx = evalCoreX(clampedU, clampedV);
        float by = evalCoreY(clampedU, clampedV);

        // Smooth linear tangent extrapolation outside [0,1]^2 so outer vertices keep moving naturally.
        final float eps = 1.0E-3f;
        if (u < 0.0f) {
            float duX = (evalCoreX(eps, clampedV) - evalCoreX(0.0f, clampedV)) / eps;
            float duY = (evalCoreY(eps, clampedV) - evalCoreY(0.0f, clampedV)) / eps;
            bx += duX * u;
            by += duY * u;
        } else if (u > 1.0f) {
            float duX = (evalCoreX(1.0f, clampedV) - evalCoreX(1.0f - eps, clampedV)) / eps;
            float duY = (evalCoreY(1.0f, clampedV) - evalCoreY(1.0f - eps, clampedV)) / eps;
            bx += duX * (u - 1.0f);
            by += duY * (u - 1.0f);
        }
        if (v < 0.0f) {
            float dvX = (evalCoreX(clampedU, eps) - evalCoreX(clampedU, 0.0f)) / eps;
            float dvY = (evalCoreY(clampedU, eps) - evalCoreY(clampedU, 0.0f)) / eps;
            bx += dvX * v;
            by += dvY * v;
        } else if (v > 1.0f) {
            float dvX = (evalCoreX(clampedU, 1.0f) - evalCoreX(clampedU, 1.0f - eps)) / eps;
            float dvY = (evalCoreY(clampedU, 1.0f) - evalCoreY(clampedU, 1.0f - eps)) / eps;
            bx += dvX * (v - 1.0f);
            by += dvY * (v - 1.0f);
        }
        out.set(bx, by);
    }

    private float evalCoreX(float u, float v) {
        return evalCoreComponent(u, v, 0);
    }

    private float evalCoreY(float u, float v) {
        return evalCoreComponent(u, v, 1);
    }

    private float evalCoreComponent(float u, float v, int comp) {
        float fu = u * (this.cols - 1);
        float fv = v * (this.rows - 1);
        int ci = Math.min(this.cols - 2, Math.max(0, (int) Math.floor(fu)));
        int ri = Math.min(this.rows - 2, Math.max(0, (int) Math.floor(fv)));
        float tu = fu - ci;
        float tv = fv - ri;

        if (this.mode == InterpolationMode.BILINEAR) {
            float p00 = cp(ci, ri, comp);
            float p10 = cp(ci + 1, ri, comp);
            float p01 = cp(ci, ri + 1, comp);
            float p11 = cp(ci + 1, ri + 1, comp);
            float top = p00 + (p10 - p00) * tu;
            float bot = p01 + (p11 - p01) * tu;
            return top + (bot - top) * tv;
        }

        // Separable 4x4 Catmull-Rom bicubic spline (passes exactly through every control knot).
        float row0 = catmullRom(cp(ci - 1, ri - 1, comp), cp(ci, ri - 1, comp), cp(ci + 1, ri - 1, comp), cp(ci + 2, ri - 1, comp), tu);
        float row1 = catmullRom(cp(ci - 1, ri, comp), cp(ci, ri, comp), cp(ci + 1, ri, comp), cp(ci + 2, ri, comp), tu);
        float row2 = catmullRom(cp(ci - 1, ri + 1, comp), cp(ci, ri + 1, comp), cp(ci + 1, ri + 1, comp), cp(ci + 2, ri + 1, comp), tu);
        float row3 = catmullRom(cp(ci - 1, ri + 2, comp), cp(ci, ri + 2, comp), cp(ci + 1, ri + 2, comp), cp(ci + 2, ri + 2, comp), tu);
        return catmullRom(row0, row1, row2, row3, tv);
    }

    private float cp(int col, int row, int comp) {
        if (col < 0) {
            return 2.0f * cp(0, row, comp) - cp(1, row, comp);
        }
        if (col >= this.cols) {
            return 2.0f * cp(this.cols - 1, row, comp) - cp(this.cols - 2, row, comp);
        }
        if (row < 0) {
            return 2.0f * cp(col, 0, comp) - cp(col, 1, comp);
        }
        if (row >= this.rows) {
            return 2.0f * cp(col, this.rows - 1, comp) - cp(col, this.rows - 2, comp);
        }
        return this.controlPoints[(row * this.cols + col) * 2 + comp];
    }

    private static float catmullRom(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        return 0.5f * ((2.0f * p1)
                + (-p0 + p2) * t
                + (2.0f * p0 - 5.0f * p1 + 4.0f * p2 - p3) * t2
                + (-p0 + 3.0f * p1 - 3.0f * p2 + p3) * t3);
    }

    /** Transforms vertex coordinates in-place without allocating inside the loop. */
    public void deformVertices(float[] vertices, int offset, int vertexCount, int stride) {
        if (!this.enabled || vertices == null || vertexCount <= 0 || stride < 2) {
            return;
        }
        float alpha = Math.max(0.0f, Math.min(1.0f, this.mix));
        if (alpha <= 0.0f) {
            return;
        }
        Vector2 out = new Vector2();
        float invW = 1.0f / this.restWidth;
        float invH = 1.0f / this.restHeight;
        int idx = offset;
        for (int i = 0; i < vertexCount; i++) {
            float vx = vertices[idx];
            float vy = vertices[idx + 1];
            float u = (vx - this.restX) * invW;
            float v = (vy - this.restY) * invH;
            evaluate(u, v, out);
            vertices[idx] = vx + (out.x - vx) * alpha;
            vertices[idx + 1] = vy + (out.y - vy) * alpha;
            idx += stride;
        }
    }

    /** Resamples the currently deformed surface onto a finer grid without losing shape. */
    public void subdivide(int newCols, int newRows) {
        int nc = Math.max(2, newCols);
        int nr = Math.max(2, newRows);
        float[] next = new float[nc * nr * 2];
        Vector2 sample = new Vector2();
        for (int r = 0; r < nr; r++) {
            float v = (float) r / (nr - 1);
            for (int c = 0; c < nc; c++) {
                float u = (float) c / (nc - 1);
                evaluate(u, v, sample);
                int idx = (r * nc + c) * 2;
                next[idx] = sample.x;
                next[idx + 1] = sample.y;
            }
        }
        this.cols = nc;
        this.rows = nr;
        this.controlPoints = next;
    }

    public WarpDeformer copy() {
        WarpDeformer copy = new WarpDeformer(this.id, this.name, this.skeletonName, this.cols, this.rows,
                this.restX, this.restY, this.restWidth, this.restHeight);
        copy.parentDeformerId = this.parentDeformerId;
        copy.controlPoints = Arrays.copyOf(this.controlPoints, this.controlPoints.length);
        copy.mode = this.mode;
        copy.targetSlotNames.addAll(this.targetSlotNames);
        copy.enabled = this.enabled;
        copy.mix = this.mix;
        copy.anchorBone = this.anchorBone;
        copy.anchorRest = this.anchorRest == null ? null : this.anchorRest.clone();
        copy.unresolvedAnchor = this.unresolvedAnchor;
        return copy;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        appendJson(sb, this);
        return sb.toString();
    }

    public static WarpDeformer fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("WarpDeformer JSON must not be blank");
        }
        return parseObject(new JsonReader().parse(json));
    }

    public static String toJsonArray(List<WarpDeformer> list) {
        StringBuilder sb = new StringBuilder(Math.max(64, list.size() * 256));
        sb.append("[\n");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",\n");
            appendJson(sb, list.get(i));
        }
        sb.append("\n]");
        return sb.toString();
    }

    public static List<WarpDeformer> fromJsonArray(String json) {
        List<WarpDeformer> out = new ArrayList<>();
        if (json == null || json.isBlank()) return out;
        JsonValue root = new JsonReader().parse(json);
        if (root == null) return out;
        if (root.isObject()) {
            out.add(parseObject(root));
            return out;
        }
        for (JsonValue item = root.child; item != null; item = item.next) {
            out.add(parseObject(item));
        }
        return out;
    }

    private static void appendJson(StringBuilder sb, WarpDeformer d) {
        sb.append("{\"id\":\"").append(escape(d.id)).append('"')
                .append(",\"name\":\"").append(escape(d.name)).append('"')
                .append(",\"skeletonName\":\"").append(escape(d.skeletonName)).append('"')
                .append(",\"parentDeformerId\":\"").append(escape(d.parentDeformerId)).append('"')
                .append(",\"cols\":").append(d.cols)
                .append(",\"rows\":").append(d.rows)
                .append(",\"restX\":").append(d.restX)
                .append(",\"restY\":").append(d.restY)
                .append(",\"restWidth\":").append(d.restWidth)
                .append(",\"restHeight\":").append(d.restHeight)
                .append(",\"mode\":\"").append(d.mode.name()).append('"')
                .append(",\"enabled\":").append(d.enabled)
                .append(",\"mix\":").append(d.mix)
                .append(",\"targetSlots\":[");
        for (int i = 0; i < d.targetSlotNames.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"').append(escape(d.targetSlotNames.get(i))).append('"');
        }
        sb.append("],\"controlPoints\":[");
        for (int i = 0; i < d.controlPoints.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(d.controlPoints[i]);
        }
        sb.append(']');
        if (d.anchorBone != null) {
            sb.append(",\"anchorBone\":\"").append(escape(d.anchorBone)).append("\",\"anchorRest\":[");
            for (int i = 0; i < d.anchorRest.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(d.anchorRest[i]);
            }
            sb.append(']');
        } else if (d.unresolvedAnchor != null) {
            sb.append(",\"anchorBoneName\":\"").append(escape(d.unresolvedAnchor)).append('"');
        }
        sb.append('}');
    }

    private static WarpDeformer parseObject(JsonValue obj) {
        WarpDeformer d = new WarpDeformer(
                obj.getString("id", ""),
                obj.getString("name", "Warp Deformer"),
                obj.getString("skeletonName", ""),
                obj.getInt("cols", 3),
                obj.getInt("rows", 3),
                obj.getFloat("restX", 0.0f),
                obj.getFloat("restY", 0.0f),
                obj.getFloat("restWidth", 100.0f),
                obj.getFloat("restHeight", 100.0f));
        String parent = obj.getString("parentDeformerId", "");
        d.parentDeformerId = parent.isBlank() ? null : parent;
        String modeStr = obj.getString("mode", InterpolationMode.CATMULL_ROM_BICUBIC.name());
        try {
            d.mode = InterpolationMode.valueOf(modeStr);
        } catch (IllegalArgumentException ignored) {
            d.mode = InterpolationMode.CATMULL_ROM_BICUBIC;
        }
        d.enabled = obj.getBoolean("enabled", true);
        d.mix = Math.max(0.0f, Math.min(1.0f, obj.getFloat("mix", 1.0f)));
        JsonValue slots = obj.get("targetSlots");
        if (slots != null && slots.isArray()) {
            for (JsonValue s = slots.child; s != null; s = s.next) {
                if (s.asString() != null && !s.asString().isBlank()) {
                    d.targetSlotNames.add(s.asString());
                }
            }
        }
        JsonValue pts = obj.get("controlPoints");
        if (pts != null && pts.isArray()) {
            int i = 0;
            for (JsonValue p = pts.child; p != null && i < d.controlPoints.length; p = p.next, i++) {
                d.controlPoints[i] = p.asFloat();
            }
        }
        JsonValue rest = obj.get("anchorRest");
        if (obj.has("anchorBone") && rest != null && rest.isArray()) {
            d.setAnchor(obj.getString("anchorBone"), rest.asFloatArray());
        } else {
            d.unresolvedAnchor = obj.getString("anchorBoneName", null);
        }
        return d;
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
