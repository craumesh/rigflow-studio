package org.rigflow.editor.export;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.export.inochi2d.Inochi2DExporter;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.PosedSlot;
import org.rigflow.editor.puppet.PuppetRigManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertTrue;

/** Reads exported Inochi2D puppets and works out where Inochi2D 0.8 shows their parts at given parameter values. */
public final class InochiPlayback {
    private InochiPlayback() {
    }

    public static JsonValue findNode(JsonValue node, String name) {
        if (name.equals(node.getString("name", ""))) return node;
        JsonValue children = node.get("children");
        if (children != null) {
            for (JsonValue c = children.child; c != null; c = c.next) {
                JsonValue hit = findNode(c, name);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    public static JsonValue param(JsonValue root, String name) {
        for (JsonValue p = root.get("param").child; p != null; p = p.next) {
            if (name.equals(p.getString("name", ""))) return p;
        }
        return null;
    }

    public static JsonValue binding(JsonValue param, int node, String prop) {
        for (JsonValue b = param.get("bindings").child; b != null; b = b.next) {
            if (b.getInt("node") == node && prop.equals(b.getString("param_name"))) return b;
        }
        return null;
    }

    /** 3x3 affine in Inochi2D's y-down space. */
    private static double[] trs(double tx, double ty, double r, double sx, double sy) {
        double c = Math.cos(r), s = Math.sin(r);
        return new double[] { c * sx, -s * sy, tx, s * sx, c * sy, ty };
    }

    private static double[] mul(double[] a, double[] b) {
        return new double[] {
                a[0] * b[0] + a[1] * b[3], a[0] * b[1] + a[1] * b[4], a[0] * b[2] + a[1] * b[5] + a[2],
                a[3] * b[0] + a[4] * b[3], a[3] * b[1] + a[4] * b[4], a[3] * b[2] + a[4] * b[5] + a[5] };
    }

    /** Linear interpolation of a binding at (x, y) normalized parameter offsets, as Inochi2D does. */
    private static double[] sampleBinding(JsonValue values, JsonValue axisPoints, double nx, double ny, int width) {
        JsonValue ax = axisPoints.get(0), ay = axisPoints.get(1);
        int ix = 0;
        double fx = 0;
        for (int i = 0; i + 1 < ax.size; i++) {
            if (nx <= ax.getFloat(i + 1) || i + 2 == ax.size) {
                ix = i;
                double span = ax.getFloat(i + 1) - ax.getFloat(i);
                fx = span > 0 ? Math.max(0, Math.min(1, (nx - ax.getFloat(i)) / span)) : 0;
                break;
            }
        }
        int iy = 0;
        double fy = 0;
        if (ay.size > 1) {
            for (int i = 0; i + 1 < ay.size; i++) {
                if (ny <= ay.getFloat(i + 1) || i + 2 == ay.size) {
                    iy = i;
                    double span = ay.getFloat(i + 1) - ay.getFloat(i);
                    fy = span > 0 ? Math.max(0, Math.min(1, (ny - ay.getFloat(i)) / span)) : 0;
                    break;
                }
            }
        }
        double[] out = new double[width];
        for (int k = 0; k < width; k++) {
            double v00 = cell(values, ix, iy, k), v10 = cell(values, Math.min(ix + 1, ax.size - 1), iy, k);
            double v0 = v00 + (v10 - v00) * fx;
            if (ay.size > 1) {
                double v01 = cell(values, ix, iy + 1, k), v11 = cell(values, Math.min(ix + 1, ax.size - 1), iy + 1, k);
                double v1 = v01 + (v11 - v01) * fx;
                v0 = v0 + (v1 - v0) * fy;
            }
            out[k] = v0;
        }
        return out;
    }

    private static double cell(JsonValue values, int ix, int iy, int k) {
        JsonValue c = values.get(ix).get(iy);
        if (c.isArray()) return c.get(k / 2).getFloat(k % 2); // deform: [[dx,dy],...]
        return c.asFloat();
    }

    /** World positions (RigFlow y-up) of a Part's vertices with Inochi2D semantics at the given parameter values. */
    public static float[] partWorld(JsonValue root, String partName, Map<String, float[]> paramValues) {
        Map<Integer, double[]> tOff = new HashMap<>(); // tx, ty, rz, sx, sy
        Map<Integer, double[]> deform = new HashMap<>();
        for (JsonValue p = root.get("param").child; p != null; p = p.next) {
            float[] v = paramValues.get(p.getString("name"));
            JsonValue min = p.get("min"), max = p.get("max"), def = p.get("defaults");
            double vx = v != null ? v[0] : def.getFloat(0);
            double vy = v != null && v.length > 1 ? v[1] : def.getFloat(1);
            double nx = (vx - min.getFloat(0)) / (max.getFloat(0) - min.getFloat(0));
            double ny = p.getBoolean("is_vec2") ? (vy - min.getFloat(1)) / (max.getFloat(1) - min.getFloat(1)) : 0;
            for (JsonValue b = p.get("bindings").child; b != null; b = b.next) {
                int node = b.getInt("node");
                String prop = b.getString("param_name");
                if (prop.equals("deform")) {
                    int width = b.get("values").get(0).get(0).size * 2;
                    double[] d = sampleBinding(b.get("values"), p.get("axis_points"), nx, ny, width);
                    double[] acc = deform.computeIfAbsent(node, k -> new double[width]);
                    for (int i = 0; i < width; i++) acc[i] += d[i];
                    continue;
                }
                double val = sampleBinding(b.get("values"), p.get("axis_points"), nx, ny, 1)[0];
                double[] o = tOff.computeIfAbsent(node, k -> new double[] { 0, 0, 0, 1, 1 });
                switch (prop) {
                    case "transform.t.x" -> o[0] += val;
                    case "transform.t.y" -> o[1] += val;
                    case "transform.r.z" -> o[2] += val;
                    case "transform.s.x" -> o[3] *= val;
                    case "transform.s.y" -> o[4] *= val;
                    default -> { }
                }
            }
        }
        List<JsonValue> path = new ArrayList<>();
        if (!pathTo(root.get("nodes"), partName, path)) throw new AssertionError("no part " + partName);
        double[] m = { 1, 0, 0, 0, 1, 0 };
        for (JsonValue n : path) {
            JsonValue tr = n.get("transform");
            double[] o = tOff.getOrDefault(n.getInt("uuid"), new double[] { 0, 0, 0, 1, 1 });
            m = mul(m, trs(tr.get("trans").getFloat(0) + o[0], tr.get("trans").getFloat(1) + o[1],
                    tr.get("rot").getFloat(2) + o[2], tr.get("scale").getFloat(0) * o[3], tr.get("scale").getFloat(1) * o[4]));
        }
        JsonValue part = path.get(path.size() - 1);
        JsonValue verts = part.get("mesh").get("verts");
        double[] d = deform.get(part.getInt("uuid"));
        float[] out = new float[verts.size];
        for (int i = 0; i + 1 < verts.size; i += 2) {
            double x = verts.getFloat(i) + (d != null ? d[i] : 0), y = verts.getFloat(i + 1) + (d != null ? d[i + 1] : 0);
            out[i] = (float) (m[0] * x + m[1] * y + m[2]);
            out[i + 1] = (float) -(m[3] * x + m[4] * y + m[5]); // back to y-up
        }
        return out;
    }

    private static boolean pathTo(JsonValue node, String name, List<JsonValue> path) {
        path.add(node);
        if (name.equals(node.getString("name", "")) && "Part".equals(node.getString("type", ""))) return true;
        JsonValue ch = node.get("children");
        if (ch != null) {
            for (JsonValue c = ch.child; c != null; c = c.next) {
                if (pathTo(c, name, path)) return true;
            }
        }
        path.remove(path.size() - 1);
        return false;
    }

    // ------------------------------------------------------------------ comparing with the preview

    /** World points of what a slot shows in the current pose, with as many points as the exported part has. */
    static float[] shown(SkeletonModel sk, SlotModel slot, int points) {
        AttachmentModel attachment = slot.activeAttachment;
        if (attachment instanceof MeshAttachmentModel mesh) return new PosedSlot(sk).mesh(slot, mesh);
        int segments = (int) Math.round(Math.sqrt(points)) - 1;
        return new PosedSlot(sk).region(slot, (RegionAttachmentModel) attachment, segments);
    }

    /** The largest distance between the vertices of a part and of the slot in the current pose. */
    static float distance(JsonValue root, SkeletonModel sk, SlotModel slot, Map<String, float[]> paramValues) {
        float[] played = partWorld(root, slot.name, paramValues);
        float[] shown = shown(sk, slot, played.length / 2);
        assertEquals("coordinates of " + slot.name, shown.length, played.length);
        double worst = 0;
        for (int i = 0; i < shown.length; i += 2) {
            worst = Math.max(worst, Math.hypot(shown[i] - played[i], shown[i + 1] - played[i + 1]));
        }
        return (float) worst;
    }

    /**
     * Exports a skeleton with a head turn while the head is turned, and expects the file to play like the preview at the
     * keys of the head angles, and the bindings and the pose to be as before.
     */
    public static void assertPlaysTheHeadTurn(String what, SkeletonModel sk, Exporter exporter) throws Exception {
        turn(sk, 15, -30, 0);
        int bindings = PuppetRigManager.allBindings().size();
        List<String> pose = pose(sk);
        JsonValue root = exporter.export();
        assertEquals(what + ": bindings after the export", bindings, PuppetRigManager.allBindings().size());
        assertEquals(what + ": animate values after the export", pose, pose(sk));
        assertNotNull(what + ": the head angles are one parameter", param(root, "ParamAngleXY"));

        List<float[]> poses = new ArrayList<>();
        float[] keys = { -30, -15, 0, 15, 30 };
        for (float x : keys) {
            for (float y : keys) poses.add(new float[] { x, y, 0 });
        }
        poses.add(new float[] { 0, 0, -30 });
        poses.add(new float[] { 0, 0, 30 });
        Map<String, float[]> front = new HashMap<>();
        turn(sk, 0, 0, 0);
        for (SlotModel slot : sk.slots) front.put(slot.name, partWorld(root, slot.name, Map.of()));
        for (float[] p : poses) {
            turn(sk, p[0], p[1], p[2]);
            Map<String, float[]> values = Map.of("ParamAngleXY", new float[] { p[0], p[1] }, "ParamAngleZ", new float[] { p[2] });
            String at = what + ": at " + p[0] + ", " + p[1] + ", " + p[2];
            float moved = 0;
            for (SlotModel slot : sk.slots) {
                float off = distance(root, sk, slot, values);
                assertTrue(at + " part " + slot.name + " is off the preview by " + off, off <= 0.05f);
                float[] played = partWorld(root, slot.name, values);
                for (int i = 0; i < played.length; i++) moved = Math.max(moved, Math.abs(played[i] - front.get(slot.name)[i]));
            }
            assertTrue(at + " the parts moved by " + moved, p[0] == 0 && p[1] == 0 && p[2] == 0 ? moved == 0 : moved > 5);
        }
    }

    public interface Exporter {
        JsonValue export() throws Exception;
    }

    static JsonValue export(SkeletonModel sk) {
        return new JsonReader().parse(Inochi2DExporter.exportInxJson(sk, "test"));
    }

    private static void turn(SkeletonModel sk, float x, float y, float z) {
        PuppetRigManager.setParameterValue("ParamAngleX", x);
        PuppetRigManager.setParameterValue("ParamAngleY", y);
        PuppetRigManager.setParameterValue("ParamAngleZ", z);
        PuppetRigManager.evaluateAndApply(sk);
    }

    private static List<String> pose(SkeletonModel sk) {
        List<String> out = new ArrayList<>();
        for (BoneModel b : sk.bones) {
            out.add(b.name + ": " + b.animateX + ", " + b.animateY + ", " + b.animateRotation + ", " + b.animateScaleX + ", " + b.animateScaleY);
        }
        return out;
    }
}
