package org.rigflow.editor.export;

import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.compositing.ExtendedBlendMode;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.MeshWeights;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.test.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/** Draw order, warps bent by hand, and swinging meshes in exported Inochi2D puppets. */
public final class Inochi2DSamplingTest {
    /** Inochi2DExporter.SWING_TOLERANCE, in pixels. */
    private static final float SWING_TOLERANCE = 0.25f;

    private static SkeletonModel skeleton() {
        SkeletonModel sk = new SkeletonModel();
        sk.name = "sampled";
        return sk;
    }

    private static BoneModel bone(SkeletonModel sk, String name, BoneModel parent, float x, float y, float rotation, float length) {
        BoneModel b = new BoneModel();
        b.skeleton = sk;
        b.name = name;
        b.parent = parent;
        b.setupX = b.animateX = x;
        b.setupY = b.animateY = y;
        b.setupRotation = b.animateRotation = rotation;
        b.length = length;
        sk.bones.add(b);
        return b;
    }

    private static SlotModel slot(SkeletonModel sk, String name, BoneModel bone, AttachmentModel attachment) {
        SlotModel slot = new SlotModel();
        slot.skeleton = sk;
        slot.name = name;
        slot.bone = bone;
        attachment.slot = slot;
        slot.activeAttachment = attachment;
        sk.slots.add(slot);
        sk.drawOrder.add(slot);
        return slot;
    }

    private static RegionAttachmentModel region(float width, float height) {
        RegionAttachmentModel r = new RegionAttachmentModel();
        r.name = "region";
        r.width = width;
        r.height = height;
        return r;
    }

    @Test(timeout = 60000)
    public void partsAreStackedInDrawOrder() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = skeleton();
            BoneModel root = bone(sk, "root", null, 0, 0, 0, 0);
            for (String name : List.of("a", "b", "c")) slot(sk, name, root, region(10, 10));
            sk.drawOrder.clear();
            for (String name : List.of("b", "c", "a")) sk.drawOrder.add(sk.findSlot(name));
            JsonValue nodes = InochiPlayback.export(sk).get("nodes");
            // Inochi2D draws parts with a higher zsort first.
            List<String> backToFront = new ArrayList<>(List.of("a", "b", "c"));
            backToFront.sort((x, y) -> Float.compare(InochiPlayback.findNode(nodes, y).getFloat("zsort"),
                    InochiPlayback.findNode(nodes, x).getFloat("zsort")));
            assertEquals("back to front", List.of("b", "c", "a"), backToFront);
        });
    }

    @Test(timeout = 60000)
    public void aWarpBentByHandIsPartOfTheMesh() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = skeleton();
            BoneModel root = bone(sk, "root", null, 0, 0, 0, 0);
            SlotModel face = slot(sk, "face", bone(sk, "head", root, 20, 100, 30, 0), region(60, 40));
            PuppetRigManager.initializeStandardVtuberRig();
            WarpDeformer warp = WarpDeformer.createUniform("byHand", "byHand", sk.name, 3, 3, -30, 50, 100, 100, List.of("face"));
            WarpDeformerManager.addOrUpdate(warp);
            float[] flat = InochiPlayback.partWorld(InochiPlayback.export(sk), "face", Map.of());
            warp.setControlPoint(1, 1, warp.getControlPointX(1, 1) + 18, warp.getControlPointY(1, 1) - 9);
            float[] bent = warp.controlPoints.clone();

            JsonValue exported = InochiPlayback.export(sk);
            assertTrue("the warp stays bent", Arrays.equals(bent, warp.controlPoints));
            float off = InochiPlayback.distance(exported, sk, face, Map.of());
            assertTrue("the part is off the preview by " + off, off <= 0.01f);
            float[] played = InochiPlayback.partWorld(exported, "face", Map.of());
            float moved = 0;
            for (int i = 0; i < flat.length; i++) moved = Math.max(moved, Math.abs(flat[i] - played[i]));
            assertTrue("the bend shows: " + moved, moved > 10);
            int node = InochiPlayback.findNode(exported.get("nodes"), "face").getInt("uuid");
            for (JsonValue p = exported.get("param").child; p != null; p = p.next) {
                assertTrue("no parameter bends the part", InochiPlayback.binding(p, node, "deform") == null);
            }
        });
    }

    // ------------------------------------------------------------------ swinging

    /** A strip along two bones of the chain, bound to both around the joint between them. */
    private static MeshAttachmentModel strip(SkeletonModel sk, BoneModel first, BoneModel second, float length) {
        MeshAttachmentModel mesh = new MeshAttachmentModel();
        mesh.name = "strip";
        int columns = 9;
        for (int c = 0; c < columns; c++) {
            float u = c / (columns - 1.0f);
            mesh.vertices.addAll(u * length * 2, -12, u * length * 2, 12);
            mesh.regionUvs.addAll(u, 1, u, 0);
            if (c == 0) continue;
            short k = (short) (c * 2);
            mesh.triangles.addAll((short) (k - 2), k, (short) (k + 1));
            mesh.triangles.addAll((short) (k - 2), (short) (k + 1), (short) (k - 1));
        }
        mesh.width = length * 2;
        mesh.height = 24;
        mesh.slot = sk.findSlot("strip");
        MeshWeights weights = new MeshWeights();
        weights.vertexAttachmentModel = mesh;
        weights.bones.add(first);
        weights.bones.add(second);
        for (int c = 0; c < columns; c++) {
            float toSecond = c / (columns - 1.0f);
            for (int side = 0; side < 2; side++) {
                WeightedVertexData data = new WeightedVertexData();
                data.floatItems.addAll(1 - toSecond, toSecond);
                weights.weights.add(data);
            }
        }
        mesh.meshWeights = weights;
        mesh.weights = weights;
        mesh.weighted = true;
        return mesh;
    }

    /** The largest distance to the preview in the middle between neighboring axis points of the physics parameter. */
    private static float worstBetweenKeys(JsonValue root, SkeletonModel sk, SpringPhysicsConfig spring) {
        JsonValue param = InochiPlayback.param(root, "Physics_" + spring.id());
        JsonValue axis = param.get("axis_points").get(0);
        // What Inochi2DExporter documents: stiffer springs swing less, and the bones after the first one a third as much.
        float gain = Math.max(0.2f, Math.min(0.9f, 1.0f - spring.strength() / 30.0f));
        float limit = Math.max(Math.abs(spring.minAngleDeg()), Math.abs(spring.maxAngleDeg()));
        float worst = 0;
        for (int i = 0; i + 1 < axis.size; i++) {
            float x = (axis.getFloat(i) + axis.getFloat(i + 1)) - 1; // the axis goes from 0 to 1, the parameter from -1 to 1
            for (int b = 0; b < spring.boneNames().size(); b++) {
                BoneModel bone = sk.findBone(spring.boneNames().get(b));
                float turn = -gain * (b == 0 ? 1.0f : 0.35f) * x * 180;
                bone.animateRotation = bone.setupRotation + Math.max(-limit, Math.min(limit, turn));
            }
            worst = Math.max(worst, InochiPlayback.distance(root, sk, sk.findSlot("strip"),
                    Map.of(param.getString("name"), new float[] { x, 1 })));
        }
        for (BoneModel bone : sk.bones) bone.animateRotation = bone.setupRotation;
        return worst;
    }

    /** Leaves only the axis points at the ends, in the middle, and where the first bone stops turning. */
    private static void keepFivePoints(JsonValue param, float stop) {
        JsonValue axis = param.get("axis_points").get(0);
        float[] kept = { 0, (1 - stop) / 2, 0.5f, (1 + stop) / 2, 1 };
        for (int i = axis.size - 1; i >= 0; i--) {
            boolean keep = false;
            for (float k : kept) keep |= Math.abs(axis.getFloat(i) - k) < 1.0E-5f;
            if (keep) continue;
            axis.remove(i);
            for (JsonValue b = param.get("bindings").child; b != null; b = b.next) b.get("values").remove(i);
        }
        assertEquals("axis points left", kept.length, axis.size);
    }

    @Test(timeout = 120000)
    public void aSwingingMeshStaysOnItsArcBetweenTheKeys() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = skeleton();
            BoneModel head = bone(sk, "head", bone(sk, "root", null, 0, 0, 0, 0), 15, 300, 10, 0);
            BoneModel first = bone(sk, "hair1", head, 10, 5, -100, 80);
            BoneModel second = bone(sk, "hair2", first, 80, 0, 5, 80);
            bone(sk, "hair3", second, 80, 0, 5, 80);
            SlotModel slot = slot(sk, "strip", first, region(1, 1));
            MeshAttachmentModel mesh = strip(sk, first, second, 80);
            slot.activeAttachment = mesh;
            new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).bindPositions(mesh);
            SpringPhysicsConfig spring = SpringPhysicsConfig.fromPreset("hair", "Hair", sk.name, List.of("hair1", "hair2", "hair3"),
                    SpringPhysicsConfig.Preset.HAIR_SILKY);
            SpringPhysicsManager.addOrUpdate(spring);

            JsonValue root = InochiPlayback.export(sk);
            float worst = worstBetweenKeys(root, sk, spring);
            int points = InochiPlayback.param(root, "Physics_hair").get("axis_points").get(0).size;
            // An earlier exporter had these five points only.
            float gain = 1.0f - spring.strength() / 30.0f;
            keepFivePoints(InochiPlayback.param(root, "Physics_hair"), spring.maxAngleDeg() / (gain * 180));
            float worstOfFive = worstBetweenKeys(root, sk, spring);
            System.out.println("  swing: " + worst + " pixels off with " + points + " axis points, " + worstOfFive + " with 5");
            assertTrue("between the keys the mesh is off by " + worst, worst <= SWING_TOLERANCE * 2);
            assertTrue("with five axis points it would be off by " + worstOfFive, worstOfFive > SWING_TOLERANCE * 2);
        });
    }

    @Test(timeout = 60000)
    public void anInvertedMaskHidesWhatIsUnderIt() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = skeleton();
            BoneModel root = bone(sk, "root", null, 0, 0, 0, 0);
            for (String name : List.of("shape", "inside", "outside")) slot(sk, name, root, region(10, 10));
            for (String name : List.of("inside", "outside")) {
                SlotCompositingManager.setProfile(new SlotCompositingProfile(sk.name, name, ExtendedBlendMode.NORMAL,
                        List.of("shape"), name.equals("outside"), null, 0.0f, null, 0.0f));
            }
            JsonValue nodes = InochiPlayback.export(sk).get("nodes");
            int shape = InochiPlayback.findNode(nodes, "shape").getInt("uuid");
            for (String name : List.of("inside", "outside")) {
                JsonValue masks = InochiPlayback.findNode(nodes, name).get("masks");
                assertEquals("masks of " + name, 1, masks.size);
                assertEquals("source of the mask of " + name, shape, masks.get(0).getInt("source"));
                assertEquals("mode of the mask of " + name, name.equals("outside") ? "DodgeMask" : "Mask", masks.get(0).getString("mode"));
            }
        });
    }
}
