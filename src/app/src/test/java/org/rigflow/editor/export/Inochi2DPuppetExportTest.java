package org.rigflow.editor.export;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.compositing.ExtendedBlendMode;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.export.inochi2d.Inochi2DExporter;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.puppet.KeyformPose;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.agent.HeadlessRigPreviewRenderer;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.rigflow.test.Assert.*;

/**
 * Exports a small puppet to Inochi2D and checks the parsed JSON against the 0.8 layout: bones as a node tree, slot
 * visibility and alpha, opacity / deform / zSort / transform bindings sampled from the rig, value grids shaped
 * {@code values[x][y]}, vec2 parameters for 2D bindings, real meshes, masks, and that the export leaves the rig as it was.
 */
public class Inochi2DPuppetExportTest {
    private static final float EPS = 1.0e-3f;

    private static void near(String message, float expected, float actual, float tolerance) {
        assertTrue(message + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= tolerance);
    }

    private static RegionAttachmentModel region(String name, float x, float y, float w, float h) {
        RegionAttachmentModel r = new RegionAttachmentModel();
        r.name = name;
        r.imagePath = name;
        r.x = x;
        r.y = y;
        r.width = w;
        r.height = h;
        r.scaleX = 1.0f;
        r.scaleY = 1.0f;
        return r;
    }

    private static SlotModel slot(SkeletonModel sk, String name, BoneModel bone, Object att, float alpha, boolean visible) {
        SlotModel s = new SlotModel();
        s.skeleton = sk;
        s.name = name;
        s.bone = bone;
        s.visible = visible;
        s.setupColor.set(1, 1, 1, alpha);
        s.animateColor.set(1, 1, 1, alpha);
        if (att instanceof RegionAttachmentModel r) {
            r.slot = s;
            s.activeAttachment = r;
        } else if (att instanceof MeshAttachmentModel m) {
            s.activeAttachment = m;
        }
        sk.slots.add(s);
        sk.drawOrder.add(s);
        return s;
    }

    /** root (0,0) -> head at (0,100) pointing up; slots: face (warped), mouth_open (alpha 0), shade (alpha 0.5), ghost (hidden), body (mesh). */
    private static SkeletonModel buildPuppet() {
        SkeletonModel sk = new SkeletonModel();
        sk.project = new Project();
        sk.name = "InoQA";
        BoneModel root = new BoneModel();
        root.skeleton = sk;
        root.name = "root";
        sk.bones.add(root);
        BoneModel head = new BoneModel();
        head.skeleton = sk;
        head.name = "head";
        head.parent = root;
        head.setupY = 100.0f;
        head.animateY = 100.0f;
        head.setupRotation = 90.0f;
        head.animateRotation = 90.0f;
        sk.bones.add(head);

        slot(sk, "face", head, region("face", 20, 0, 40, 40), 1.0f, true);
        slot(sk, "mouth_open", head, region("mouth_open", 8, 0, 10, 6), 0.0f, true);
        slot(sk, "shade", head, region("shade", 25, 0, 12, 12), 0.5f, true);
        slot(sk, "ghost", head, region("ghost", 0, 0, 8, 8), 1.0f, false);
        MeshAttachmentModel mesh = new MeshAttachmentModel();
        mesh.name = "body";
        mesh.imagePath = "body";
        mesh.vertices.addAll(-30, 0, 30, 0, 30, 80, -30, 80);
        mesh.regionUvs.addAll(0, 1, 1, 1, 1, 0, 0, 0);
        mesh.triangles.addAll((short) 0, (short) 1, (short) 2, (short) 0, (short) 2, (short) 3);
        mesh.width = 60;
        mesh.height = 80;
        slot(sk, "body", root, mesh, 1.0f, true);
        return sk;
    }

    private static void rig(SkeletonModel sk) {
        PuppetRigManager.clear();
        PuppetRigManager.initializeStandardVtuberRig();
        WarpDeformerManager.clear();
        SlotCompositingManager.clear();
        SpringPhysicsManager.clear();

        // mouth swap: alpha 0 -> 1 on ParamMouthOpenY
        ParameterBinding mouth = new ParameterBinding("mouth_swap", ParameterBinding.TargetKind.SLOT_OPACITY, "mouth_open",
                List.of("ParamMouthOpenY"), List.of(new float[] { 0.0f, 1.0f }), 0, 0, false);
        mouth.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0.0f, null), 0);
        mouth.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 1.0f, null), 1);
        PuppetRigManager.addBinding(mouth);

        // head roll on ParamAngleZ
        ParameterBinding roll = new ParameterBinding("head_roll", ParameterBinding.TargetKind.BONE, "head",
                List.of("ParamAngleZ"), List.of(new float[] { -30.0f, 0.0f, 30.0f }), 0, 0, false);
        roll.setKeyform(new KeyformPose(0, 0, 20.0f, 0, 0, 0, null), 0);
        roll.setKeyform(KeyformPose.IDENTITY, 1);
        roll.setKeyform(new KeyformPose(0, 0, -20.0f, 0, 0, 0, null), 2);
        PuppetRigManager.addBinding(roll);

        // warp on the face: the whole lattice slides 10 world units along +x at ParamAngleX = 30 (and -10 at -30)
        WarpDeformer w = WarpDeformer.createUniform("face_warp", "Face", sk.name, 3, 3, -30, 90, 60, 60, List.of("face"));
        WarpDeformerManager.addOrUpdate(w);
        ParameterBinding yaw = new ParameterBinding("face_yaw", ParameterBinding.TargetKind.WARP_DEFORMER, "face_warp",
                List.of("ParamAngleX"), List.of(new float[] { -30.0f, 0.0f, 30.0f }), 3, 3, false);
        float[] left = new float[18], right = new float[18];
        for (int i = 0; i < 18; i += 2) {
            left[i] = -10.0f;
            right[i] = 10.0f;
        }
        yaw.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, left), 0);
        yaw.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, new float[18]), 1);
        yaw.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, right), 2);
        PuppetRigManager.addBinding(yaw);

        // the mouth moves 3 places back in draw order when the head turns to -30
        ParameterBinding order = new ParameterBinding("mouth_order", ParameterBinding.TargetKind.SLOT_DRAW_ORDER, "mouth_open",
                List.of("ParamAngleX"), List.of(new float[] { -30.0f, 0.0f, 30.0f }), 0, 0, false);
        order.setKeyform(new KeyformPose(-3.0f, 0, 0, 0, 0, 0, null), 0);
        order.setKeyform(KeyformPose.IDENTITY, 1);
        order.setKeyform(KeyformPose.IDENTITY, 2);
        PuppetRigManager.addBinding(order);

        // a 2D binding (eyeball X/Y) moving the head: dx = 5 * x, dy = 2 * y
        float[] k = { -1.0f, 0.0f, 1.0f };
        ParameterBinding gaze = new ParameterBinding("gaze", ParameterBinding.TargetKind.BONE, "head",
                List.of("ParamEyeBallX", "ParamEyeBallY"), List.of(k, k), 0, 0, false);
        for (int ix = 0; ix < 3; ix++) {
            for (int iy = 0; iy < 3; iy++) {
                gaze.setKeyform(new KeyformPose(5.0f * k[ix], 2.0f * k[iy], 0, 0, 0, 0, null), ix, iy);
            }
        }
        PuppetRigManager.addBinding(gaze);

        // the shade is clipped by the face
        SlotCompositingManager.setProfile(new SlotCompositingProfile(sk.name, "shade", ExtendedBlendMode.NORMAL,
                List.of("face"), false, null, 0.0f, null, 0.0f));
    }

    private static void cleanup() {
        PuppetRigManager.clear();
        WarpDeformerManager.clear();
        SlotCompositingManager.clear();
        SpringPhysicsManager.clear();
    }

    private static JsonValue findNode(JsonValue node, String name) {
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

    private static JsonValue param(JsonValue root, String name) {
        for (JsonValue p = root.get("param").child; p != null; p = p.next) {
            if (name.equals(p.getString("name", ""))) return p;
        }
        return null;
    }

    private static JsonValue binding(JsonValue param, int node, String prop) {
        for (JsonValue b = param.get("bindings").child; b != null; b = b.next) {
            if (b.getInt("node") == node && prop.equals(b.getString("param_name"))) return b;
        }
        return null;
    }

    @Test(timeout = 120000)
    public void partsKeepSetupVisibilityAndOpacity() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildPuppet();
            rig(sk);
            try {
                JsonValue root = new JsonReader().parse(Inochi2DExporter.exportInxJson(sk, "QA"));
                JsonValue nodes = root.get("nodes");
                JsonValue face = findNode(nodes, "face");
                JsonValue mouth = findNode(nodes, "mouth_open");
                JsonValue shade = findNode(nodes, "shade");
                JsonValue ghost = findNode(nodes, "ghost");
                assertNotNull("face part", face);
                near("face opacity", 1.0f, face.getFloat("opacity"), EPS);
                near("shade keeps its 0.5 alpha", 0.5f, shade.getFloat("opacity"), EPS);
                assertFalse("hidden slot exported disabled", ghost.getBoolean("enabled"));
                assertTrue("visible slot enabled", face.getBoolean("enabled"));
                // mouth_open: alpha 0 at rest, carried by its opacity binding (Inochi2D multiplies part opacity by it)
                near("bound part keeps base opacity 1", 1.0f, mouth.getFloat("opacity"), EPS);
                JsonValue open = param(root, "ParamMouthOpenY");
                JsonValue b = binding(open, mouth.getInt("uuid"), "opacity");
                assertNotNull("mouth opacity binding on ParamMouthOpenY", b);
                JsonValue vals = b.get("values");
                assertEquals("one row per axis point", open.get("axis_points").get(0).size, vals.size);
                near("closed: invisible", 0.0f, vals.get(0).getFloat(0), EPS);
                near("open: visible", 1.0f, vals.get(vals.size - 1).getFloat(0), EPS);
                assertEquals("isSet has the same shape", vals.size, b.get("isSet").size);
                // the hidden-at-rest mouth is under the head bone node
                JsonValue headNode = findNode(nodes, "head");
                assertNotNull("mouth sits under the head bone", findNode(headNode, "mouth_open"));
                // clip mask
                JsonValue masks = shade.get("masks");
                assertNotNull("shade has a mask", masks);
                assertEquals("mask source is the face", face.getInt("uuid"), masks.get(0).getInt("source"));
            } finally {
                cleanup();
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void bindingsAreSampledFromTheRig() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildPuppet();
            rig(sk);
            try {
                JsonValue root = new JsonReader().parse(Inochi2DExporter.exportInxJson(sk, "QA"));
                JsonValue nodes = root.get("nodes");
                JsonValue head = findNode(nodes, "head");
                int headUuid = head.getInt("uuid");
                // bone node in Inochi2D's y-down space
                JsonValue tr = head.get("transform");
                near("head y mirrored", -100.0f, tr.get("trans").getFloat(1), EPS);
                near("head rotation in radians, mirrored", (float) -Math.toRadians(90), tr.get("rot").getFloat(2), EPS);
                // head roll: +20 deg at ParamAngleZ = -30 -> -0.349 rad in y-down space
                JsonValue rollB = binding(param(root, "ParamAngleZ"), headUuid, "transform.r.z");
                assertNotNull("ParamAngleZ rotates the head node", rollB);
                near("roll at -30", (float) -Math.toRadians(20), rollB.get("values").get(0).getFloat(0), EPS);
                near("no roll at 0", 0.0f, rollB.get("values").get(1).getFloat(0), EPS);
                // the 2D eyeball binding becomes one vec2 parameter with a 3x3 grid
                JsonValue gaze = param(root, "ParamEyeBallXY");
                assertNotNull("vec2 parameter for the 2D binding", gaze);
                assertTrue("is_vec2", gaze.getBoolean("is_vec2"));
                assertNull("ParamEyeBallX folded into the vec2", param(root, "ParamEyeBallX"));
                JsonValue gx = binding(gaze, headUuid, "transform.t.x");
                assertNotNull("gaze moves the head along its local x", gx);
                assertEquals("3 x-points", 3, gx.get("values").size);
                assertEquals("3 y-points", 3, gx.get("values").get(0).size);
                near("dx at x=+1", 5.0f, gx.get("values").get(2).getFloat(1), EPS);
                near("dx at x=-1", -5.0f, gx.get("values").get(0).getFloat(1), EPS);
                JsonValue gy = binding(gaze, headUuid, "transform.t.y");
                near("dy at y=+1, mirrored", -2.0f, gy.get("values").get(1).getFloat(2), EPS);
                // warp on the face: a deform binding with one [dx,dy] per vertex
                JsonValue face = findNode(nodes, "face");
                int faceVerts = face.get("mesh").get("verts").size / 2;
                assertTrue("warped region exported as a grid mesh (" + faceVerts + " verts)", faceVerts > 4);
                JsonValue def = binding(param(root, "ParamAngleX"), face.getInt("uuid"), "deform");
                assertNotNull("face deform binding on ParamAngleX", def);
                JsonValue atRest = def.get("values").get(1).get(0);
                JsonValue atRight = def.get("values").get(2).get(0);
                assertEquals("one offset per vertex", faceVerts, atRight.size);
                for (int v = 0; v < faceVerts; v++) {
                    float rx = atRest.get(v).getFloat(0), ry = atRest.get(v).getFloat(1);
                    assertTrue("no offset at rest", Math.abs(rx) < EPS && Math.abs(ry) < EPS);
                    // world +x 10 seen from the head (rotated 90 deg): local (0,-10) y-up = (0,+10) in Inochi2D y-down
                    near("vertex " + v + " local dx", 0.0f, atRight.get(v).getFloat(0), 0.05f);
                    near("vertex " + v + " local dy", 10.0f, atRight.get(v).getFloat(1), 0.05f);
                }
                // draw order: mouth goes 3 places back at ParamAngleX = -30 -> zSort +0.03
                JsonValue z = binding(param(root, "ParamAngleX"), findNode(nodes, "mouth_open").getInt("uuid"), "zSort");
                assertNotNull("mouth zSort binding", z);
                near("zSort at -30", 0.03f, z.get("values").get(0).getFloat(0), EPS);
                // the mesh slot keeps its triangulation
                JsonValue body = findNode(nodes, "body").get("mesh");
                assertEquals("mesh vertices", 8, body.get("verts").size);
                assertEquals("mesh triangles", 6, body.get("indices").size);
                near("mesh v flipped to y-down", -80.0f, body.get("verts").getFloat(5), EPS);
            } finally {
                cleanup();
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void exportLeavesTheRigAsItWasAndPacksTextures() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildPuppet();
            rig(sk);
            try {
                PuppetRigManager.setParameterValue("ParamAngleZ", 15.0f);
                PuppetRigManager.setParameterValue("ParamMouthOpenY", 0.4f);
                PuppetRigManager.evaluateAndApply(sk);
                BoneModel head = sk.findBone("head");
                float rot = head.animateRotation;
                float mouthAlpha = sk.findSlot("mouth_open").animateColor.a;
                byte[] png = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A };
                byte[] inp = Inochi2DExporter.exportInpAutoTextures(sk, "QA",
                        Map.of("face", png, "mouth_open", png, "shade", png, "ghost", png, "body", png));
                near("params restored", 15.0f, PuppetRigManager.getParameterValue("ParamAngleZ"), EPS);
                near("head pose restored", rot, head.animateRotation, EPS);
                near("slot alpha restored", mouthAlpha, sk.findSlot("mouth_open").animateColor.a, EPS);
                ByteBuffer bb = ByteBuffer.wrap(inp).order(ByteOrder.BIG_ENDIAN);
                bb.position(8);
                int jsonLen = bb.getInt();
                JsonValue root = new JsonReader().parse(new String(inp, 12, jsonLen, StandardCharsets.UTF_8));
                JsonValue face = findNode(root.get("nodes"), "face");
                assertEquals("albedo texture slot 0", 0L, face.get("textures").getLong(0));
                assertEquals("no emissive texture", 4294967295L, face.get("textures").getLong(1));
                bb.position(12 + jsonLen + 8);
                assertEquals("5 textures packed", 5, bb.getInt());
            } finally {
                cleanup();
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ Inochi2D 0.8 semantics, for checking exports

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
    private static float[] inochiPartWorld(JsonValue root, String partName, Map<String, float[]> paramValues) {
        Map<Integer, double[]> tOff = new java.util.HashMap<>(); // tx, ty, rz, sx, sy
        Map<Integer, double[]> deform = new java.util.HashMap<>();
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
        java.util.List<JsonValue> path = new java.util.ArrayList<>();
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

    private static boolean pathTo(JsonValue node, String name, java.util.List<JsonValue> path) {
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

    /**
     * A blink (eye bone scale) inside a warp that squashes the head on pitch: the exported puppet, evaluated with
     * Inochi2D semantics at both parameters at once, must put the eye where the engine draws it. Before the fix the
     * blink scale also scaled the pitch deformation and the eye slid off by many units.
     */
    @Test(timeout = 120000)
    public void blinkCombinedWithPitchStaysOnTheFace() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildPuppet();
            BoneModel head = sk.findBone("head");
            BoneModel eye = new BoneModel();
            eye.skeleton = sk;
            eye.name = "eye";
            eye.parent = head;
            eye.setupX = 70.0f; // 70 units up the head (head points up)
            eye.animateX = 70.0f;
            sk.bones.add(eye);
            SlotModel eyeSlot = slot(sk, "eye", eye, region("eye", 0, 0, 30, 16), 1.0f, true);
            PuppetRigManager.clear();
            PuppetRigManager.initializeStandardVtuberRig();
            WarpDeformerManager.clear();
            SlotCompositingManager.clear();
            SpringPhysicsManager.clear();
            try {
                // head-anchored warp: at ParamAngleY = 30 the lattice squashes to 70% of its height about y = 100
                WarpDeformer w = WarpDeformer.createUniform("head_warp", "Head", sk.name, 3, 3, -60, 100, 120, 120, List.of("eye"));
                w.anchorBoneName = "head";
                WarpDeformerManager.addOrUpdate(w);
                float[] squash = new float[18];
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        float y = 100 + r * 60.0f;
                        squash[(r * 3 + c) * 2 + 1] = (100 + (y - 100) * 0.7f) - y;
                    }
                }
                ParameterBinding pitch = new ParameterBinding("pitch", ParameterBinding.TargetKind.WARP_DEFORMER, "head_warp",
                        List.of("ParamAngleY"), List.of(new float[] { -30.0f, 0.0f, 30.0f }), 3, 3, false);
                pitch.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, new float[18]), 0);
                pitch.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, new float[18]), 1);
                pitch.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, squash), 2);
                PuppetRigManager.addBinding(pitch);
                // blink: the eye bone's local x (world vertical) squashes to 15% when ParamEyeLOpen = 0
                ParameterBinding blink = new ParameterBinding("blink", ParameterBinding.TargetKind.BONE, "eye",
                        List.of("ParamEyeLOpen"), List.of(new float[] { 0.0f, 1.0f }), 0, 0, false);
                blink.setKeyform(new KeyformPose(0, 0, 0, -0.85f, 0, 0, null), 0);
                blink.setKeyform(KeyformPose.IDENTITY, 1);
                PuppetRigManager.addBinding(blink);

                JsonValue root = new JsonReader().parse(Inochi2DExporter.exportInxJson(sk, "QA"));
                float worst = 0.0f;
                for (float[] pose : new float[][] { { 30, 0.5f }, { 30, 0.0f }, { 0, 0.3f }, { 30, 1.0f } }) {
                    PuppetRigManager.setParameterValue("ParamAngleY", pose[0]);
                    PuppetRigManager.setParameterValue("ParamEyeLOpen", pose[1]);
                    for (BoneModel b : sk.bones) {
                        b.animateX = b.setupX; b.animateY = b.setupY; b.animateRotation = b.setupRotation;
                        b.animateScaleX = b.setupScaleX; b.animateScaleY = b.setupScaleY;
                    }
                    w.resetToRest();
                    PuppetRigManager.evaluateAndApply(sk);
                    float[] local = new float[11 * 11 * 2];
                    HeadlessRigPreviewRenderer.regionGrid((RegionAttachmentModel) eyeSlot.activeAttachment, 10, local, null);
                    float[] engine = HeadlessRigPreviewRenderer.deformSlotLocalPoints(sk, eyeSlot, local);
                    float[] ino = inochiPartWorld(root, "eye", Map.of("ParamAngleY", new float[] { pose[0] },
                            "ParamEyeLOpen", new float[] { pose[1] }));
                    assertEquals("same vertex count", engine.length, ino.length);
                    for (int i = 0; i < engine.length; i++) worst = Math.max(worst, Math.abs(engine[i] - ino[i]));
                }
                System.out.println("  blink+pitch: worst vertex error " + worst + " units");
                // Inochi2D adds per-parameter deforms, so the cross term (warp squash - 1) x (blink travel) remains:
                // 0.3 x 12.75 = 3.8 units here. Scaling the pitch deform by the blink (the old export) was off by ~18.
                assertTrue("eye stays within the cross-term bound of the engine (" + worst + ")", worst < 4.5f);
            } finally {
                cleanup();
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void texturesArePremultipliedForInochi2D() throws Exception {
        BufferedImage img = new BufferedImage(4, 1, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, 0x00FFFFFF); // invisible white: must become 0,0,0,0
        img.setRGB(1, 0, 0x80FF8040); // half alpha
        img.setRGB(2, 0, 0xFF102030); // opaque stays
        img.setRGB(3, 0, 0x01FFFFFF);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildPuppet();
            rig(sk);
            try {
                byte[] inp = Inochi2DExporter.exportInpAutoTextures(sk, "QA", Map.of("face", png.toByteArray()));
                ByteBuffer bb = ByteBuffer.wrap(inp).order(ByteOrder.BIG_ENDIAN);
                bb.position(8);
                int jsonLen = bb.getInt();
                bb.position(12 + jsonLen + 8);
                assertEquals("one texture", 1, bb.getInt());
                int len = bb.getInt();
                bb.get(); // format
                byte[] data = new byte[len];
                bb.get(data);
                BufferedImage back = ImageIO.read(new ByteArrayInputStream(data));
                int[] px = back.getRGB(0, 0, 4, 1, null, 0, 4);
                assertEquals("alpha 0 -> all zero", 0L, px[0] & 0xFFFFFFFFL);
                assertEquals("half alpha red premultiplied", 128L, (px[1] >>> 16) & 0xFF);
                assertEquals("half alpha green premultiplied", 64L, (px[1] >>> 8) & 0xFF);
                assertEquals("opaque unchanged", 0xFF102030L, px[2] & 0xFFFFFFFFL);
                for (int c : px) {
                    int a = c >>> 24;
                    assertTrue("rgb <= alpha", ((c >>> 16) & 0xFF) <= a && ((c >>> 8) & 0xFF) <= a && (c & 0xFF) <= a);
                }
                JsonValue root = new JsonReader().parse(new String(inp, 12, jsonLen, StandardCharsets.UTF_8));
                assertEquals("unresolved image gets no texture", 4294967295L,
                        findNode(root.get("nodes"), "mouth_open").get("textures").getLong(0));
            } finally {
                cleanup();
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void springChainsBecomeSimplePhysicsDrivingAParameter() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildPuppet();
            BoneModel hair = new BoneModel();
            hair.skeleton = sk;
            hair.name = "hair";
            hair.parent = sk.findBone("head");
            hair.setupX = 40.0f;
            hair.animateX = 40.0f;
            hair.setupRotation = 180.0f;
            hair.animateRotation = 180.0f;
            sk.bones.add(hair);
            slot(sk, "hair", hair, region("hair", 30, 0, 60, 14), 1.0f, true);
            rig(sk);
            try {
                SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset("hair_chain", "Hair", sk.name, List.of("hair"),
                        SpringPhysicsConfig.Preset.HAIR_SILKY));
                JsonValue root = new JsonReader().parse(Inochi2DExporter.exportInxJson(sk, "QA"));
                JsonValue phys = findNode(root.get("nodes"), "hair_chain");
                assertNotNull("SimplePhysics node", phys);
                assertEquals("type", "SimplePhysics", phys.getString("type"));
                assertNotNull("it sits under the chain root's parent (head)", findNode(findNode(root.get("nodes"), "head"), "hair_chain"));
                JsonValue p = param(root, "Physics_hair_chain");
                assertNotNull("physics parameter", p);
                assertTrue("vec2 (angle, length)", p.getBoolean("is_vec2"));
                assertEquals("node drives the parameter", p.getInt("uuid"), phys.getInt("param"));
                assertTrue("pendulum length set", phys.getFloat("length") > 1.0f);
                assertEquals("map mode", "AngleLength", phys.getString("map_mode"));
                JsonValue rz = binding(p, findNode(root.get("nodes"), "hair").getInt("uuid"), "transform.r.z");
                assertNotNull("swing rotates the hair bone", rz);
                JsonValue vals = rz.get("values");
                float left = vals.get(0).get(0).asFloat(), mid = vals.get(vals.size / 2).get(0).asFloat();
                assertTrue("swing to one side rotates the bone (" + left + ")", Math.abs(left) > 0.1f);
                near("no rotation at rest", 0.0f, mid, EPS);
                assertTrue("a negative swing angle rotates the bone the other way (y-down)", left < 0.0f);
            } finally {
                cleanup();
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void secondParameterOnAHiddenSlotBecomesAMultiplier() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildPuppet();
            rig(sk);
            try {
                // mouth_open (hidden at rest) is shown by MouthOpenY and hidden again by MouthForm = 1
                ParameterBinding form = new ParameterBinding("form_hide", ParameterBinding.TargetKind.SLOT_OPACITY, "mouth_open",
                        List.of("ParamMouthForm"), List.of(new float[] { -1.0f, 0.0f, 1.0f }), 0, 0, false);
                form.setKeyform(KeyformPose.IDENTITY, 0);
                form.setKeyform(KeyformPose.IDENTITY, 1);
                form.setKeyform(new KeyformPose(0, 0, 0, 0, 0, -1.0f, null), 2);
                PuppetRigManager.addBinding(form);
                JsonValue root = new JsonReader().parse(Inochi2DExporter.exportInxJson(sk, "QA"));
                int mouth = findNode(root.get("nodes"), "mouth_open").getInt("uuid");
                JsonValue owner = binding(param(root, "ParamMouthOpenY"), mouth, "opacity");
                assertNotNull("MouthOpenY carries the absolute alpha", owner);
                JsonValue mult = binding(param(root, "ParamMouthForm"), mouth, "opacity");
                assertNotNull("MouthForm carries a multiplier", mult);
                JsonValue v = mult.get("values");
                near("form -1: fully shown", 1.0f, v.get(0).get(0).asFloat(), EPS);
                near("form 0: fully shown", 1.0f, v.get(1).get(0).asFloat(), EPS);
                near("form +1: hidden", 0.0f, v.get(2).get(0).asFloat(), EPS);
            } finally {
                cleanup();
            }
            return null;
        });
    }
}
