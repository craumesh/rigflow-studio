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
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;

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
                    float dx = atRight.get(v).getFloat(0), dy = atRight.get(v).getFloat(1);
                    near("vertex " + v + " slides 10 units", 10.0f, (float) Math.hypot(dx, dy), 0.05f);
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
}
