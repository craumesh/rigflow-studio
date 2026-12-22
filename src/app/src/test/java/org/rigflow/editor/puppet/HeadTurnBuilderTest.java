package org.rigflow.editor.puppet;

import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.mesh.GridMeshConverter;
import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.HeadTurnScenes.Layer;
import org.rigflow.editor.puppet.HeadTurnScenes.Picture;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.test.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNull;
import static org.rigflow.test.Assert.assertSame;
import static org.rigflow.test.Assert.assertThrows;
import static org.rigflow.test.Assert.assertTrue;

/** {@link HeadTurnRigBuilder#build}: what it changes, what it leaves alone, and undo. */
public final class HeadTurnBuilderTest {
    private static final float MOVE_TOLERANCE = 0.05f;
    private static final int[][] POSES = { { 0, 0, 0 }, { 30, 0, 0 }, { -30, 0, 0 }, { 30, 30, 30 }, { -30, -30, 15 } };

    @Test(timeout = 60000)
    public void theFrontViewStaysAndASecondCallChangesNothing() throws Exception {
        for (Map.Entry<String, Picture> e : HeadTurnScenes.PICTURES.entrySet()) {
            for (boolean template : new boolean[] { false, true }) {
                HeadTurnScenes.isolated(ws -> {
                    String what = e.getKey() + (template ? " after the template" : "");
                    AgentSession session = new AgentSession(ws);
                    SkeletonModel sk = HeadTurnScenes.load(session, ws, e.getValue());
                    if (template) HeadTurnScenes.call(session, "rig.apply_template", "{template:\"VTUBER_BUST_25D\"}");
                    Map<String, float[]> before = HeadTurnScenes.corners(sk);

                    HeadTurnRigBuilder.Report first = HeadTurnScenes.build(sk, 30);
                    HeadTurnScenes.pose(sk, 0, 0, 0);
                    assertFrontView(what, sk, before);
                    int bones = sk.bones.size;
                    Map<String, String> slots = HeadTurnScenes.bonesOfSlots(sk);
                    Map<String, float[]> placed = HeadTurnScenes.corners(sk);

                    HeadTurnRigBuilder.Report second = HeadTurnScenes.build(sk, 30);
                    HeadTurnScenes.pose(sk, 0, 0, 0);
                    assertFrontView(what + ", second call", sk, before);
                    assertEquals(what + ": bones after the second call", bones, sk.bones.size);
                    assertEquals(what + ": bones of the slots after the second call", slots, HeadTurnScenes.bonesOfSlots(sk));
                    float moved = HeadTurnScenes.largestMove(placed, HeadTurnScenes.corners(sk));
                    assertTrue(what + ": second call moved art by " + moved, moved == 0.0f);
                    assertEquals(what + ": parts of the second call", first.parts(), second.parts());
                    assertEquals(what + ": notes of the second call", first.notes(), second.notes());
                });
            }
        }
    }

    /** Compares the corners of the images as shown, with bones and warps, to where they were. */
    private static void assertFrontView(String what, SkeletonModel sk, Map<String, float[]> before) {
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
        for (SlotModel slot : sk.slots) {
            float[] shown = HeadTurnScenes.bend(sk, slot.name, HeadTurnScenes.corners(slot, world), world);
            float moved = HeadTurnScenes.difference(before.get(slot.name), shown);
            assertTrue(what + ": " + slot.name + " moved " + moved, moved <= MOVE_TOLERANCE);
        }
    }

    @Test(timeout = 60000)
    public void buildingAgainGivesTheSameShapes() throws Exception {
        for (Map.Entry<String, Picture> e : HeadTurnScenes.PICTURES.entrySet()) {
            HeadTurnScenes.isolated(ws -> {
                SkeletonModel sk = HeadTurnScenes.load(ws, e.getValue());
                HeadTurnScenes.build(sk, 30);
                Map<String, float[]> first = shapes(sk);
                HeadTurnScenes.build(sk, 30);
                assertSameShapes(e.getKey(), first, shapes(sk));
            });
        }
    }

    /** Every slot in every pose as shown, with bones and warps. */
    private static Map<String, float[]> shapes(SkeletonModel sk) {
        Map<String, float[]> out = new LinkedHashMap<>();
        for (int[] p : POSES) {
            HeadTurnScenes.pose(sk, p[0], p[1], p[2]);
            BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
            for (SlotModel slot : sk.slots) {
                out.put(slot.name + " at " + Arrays.toString(p), HeadTurnScenes.bend(sk, slot.name, HeadTurnScenes.art(slot, world), world));
            }
        }
        return out;
    }

    private static void assertSameShapes(String what, Map<String, float[]> expected, Map<String, float[]> actual) {
        assertEquals(what + ": slots", expected.keySet(), actual.keySet());
        String where = "";
        float max = 0.0f;
        for (Map.Entry<String, float[]> e : expected.entrySet()) {
            float moved = HeadTurnScenes.difference(e.getValue(), actual.get(e.getKey()));
            if (moved <= max) continue;
            max = moved;
            where = e.getKey();
        }
        assertTrue(what + ": " + where + " moved " + max, max <= 0.01f);
    }

    @Test
    public void settingsOutOfRangeAreRejected() {
        float[][] bad = { { 0.5f, 1, 0.12f }, { 45.5f, 1, 0.12f }, { Float.NaN, 1, 0.12f }, { 30, -0.1f, 0.12f }, { 30, 1.6f, 0.12f },
                { 30, Float.NaN, 0.12f }, { 30, 1, -0.1f }, { 30, 1, 0.6f }, { 30, 1, Float.NaN } };
        for (float[] s : bad) {
            assertThrows("settings " + s[0] + ", " + s[1] + ", " + s[2], IllegalArgumentException.class,
                    () -> new HeadTurnRigBuilder.Settings(s[0], s[1], s[2]));
        }
        new HeadTurnRigBuilder.Settings(1, 0, 0);
        new HeadTurnRigBuilder.Settings(45, 1.5f, 0.5f);
    }

    @Test(timeout = 60000)
    public void withoutAFaceNothingChanges() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.picture(
                    Layer.of("상자", "", 300, 300, 400, 400), Layer.of("배경", "", 0, 0, 1000, 1000)));
            assertRefused(sk);
        });
    }

    @Test(timeout = 60000)
    public void inAnimateModeNothingChanges() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.SECOND);
            boolean previous = EditorGlobals.editor.animateMode;
            EditorGlobals.editor.animateMode = true;
            try {
                assertRefused(sk);
            } finally {
                EditorGlobals.editor.animateMode = previous;
            }
        });
    }

    private static void assertRefused(SkeletonModel sk) {
        List<Object> before = HeadTurnScenes.everything(sk);
        HeadTurnRigBuilder.Report report = HeadTurnRigBuilder.build(sk, HeadTurnRigBuilder.Settings.defaults(), Map.of());
        assertFalse("the head turn is refused", report.ok());
        assertTrue("the error says why", !report.error().isBlank());
        assertEquals("bones, attachments, warps, and bindings", before, HeadTurnScenes.everything(sk));
    }

    @Test(timeout = 60000)
    public void aNecklaceInTheHeadFolderDoesNotTilt() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.picture(
                    Layer.of("얼굴", "머리", 300, 300, 400, 400), Layer.of("앞머리", "머리", 280, 260, 440, 200),
                    Layer.of("목걸이", "머리", 420, 740, 160, 60)));
            Map<String, float[]> before = HeadTurnScenes.corners(sk);
            HeadTurnRigBuilder.Report report = HeadTurnScenes.build(sk, 30);
            SlotModel necklace = sk.findSlot("목걸이");
            assertFalse("the necklace is not on the head bone", sk.findBone(report.headBone()).isAncestorOf(necklace.bone));
            assertTrue("a note says that the necklace moved: " + report.notes(), saysMoved(report));
            HeadTurnRigBuilder.Report again = HeadTurnScenes.build(sk, 30);
            assertFalse("nothing moves the second time: " + again.notes(), saysMoved(again));
            HeadTurnScenes.pose(sk, 0, 0, 30);
            BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
            float moved = HeadTurnScenes.difference(before.get("목걸이"),
                    HeadTurnScenes.bend(sk, "목걸이", HeadTurnScenes.corners(necklace, world), world));
            assertTrue("the necklace moved " + moved, moved <= MOVE_TOLERANCE);
            float face = HeadTurnScenes.difference(before.get("얼굴"), HeadTurnScenes.corners(sk.findSlot("얼굴"), world));
            assertTrue("the face tilts: " + face, face > 10.0f);
        });
    }

    private static boolean saysMoved(HeadTurnRigBuilder.Report report) {
        return report.notes().stream().anyMatch(n -> n.startsWith("'목걸이' is no part of the head and moved from bone "));
    }

    // ------------------------------------------------------------------ the neck

    private static MeshAttachmentModel neckMesh(SkeletonModel sk) {
        return (MeshAttachmentModel) sk.findSlot("목").activeAttachment;
    }

    private static List<String> weightBones(MeshAttachmentModel mesh) {
        List<String> out = new ArrayList<>();
        for (BoneModel bone : mesh.weights.bones) out.add(bone.name);
        return out;
    }

    /** The shares of the bones and the places on them, for every vertex. */
    private static List<String> weightValues(MeshAttachmentModel mesh) {
        List<String> out = new ArrayList<>();
        for (WeightedVertexData data : mesh.weights.weights) out.add(data.floatItems + " at " + data.boneLocalPositions);
        return out;
    }

    @Test(timeout = 60000)
    public void theNeckFollowsTheHeadBoneNotTheSlider() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.SECOND);
            BoneModel head = sk.findBone(HeadTurnScenes.build(sk, 30).headBone());
            SlotModel neck = sk.findSlot("목");
            BoneWorldMatrix setup = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
            float[] front = HeadTurnScenes.art(neck, setup);
            float[] pivot = setup.of(head);

            HeadTurnScenes.pose(sk, 0, 0, 0);
            float[] level = shownNeck(sk);
            head.animateRotation = head.setupRotation + 20;
            float[] tilted = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE).meshVertices(neck, neckMesh(sk));
            float top = Float.NEGATIVE_INFINITY;
            for (int i = 1; i < front.length; i += 2) top = Math.max(top, front[i]);
            double cos = Math.cos(Math.toRadians(20)), sin = Math.sin(Math.toRadians(20)), off = 0;
            for (int i = 0; i < front.length; i += 2) {
                if (front[i + 1] < top - 0.01f) continue;
                double dx = front[i] - pivot[4], dy = front[i + 1] - pivot[5];
                off = Math.max(off, Math.hypot(pivot[4] + dx * cos - dy * sin - tilted[i], pivot[5] + dx * sin + dy * cos - tilted[i + 1]));
            }
            assertTrue("the top of the neck is off the tilted head by " + off, off <= 0.1);

            // Playing an animation and exporting images put the bones back without the slider.
            HeadTurnScenes.pose(sk, 0, 0, 30);
            assertTrue("the slider tilts the neck", HeadTurnScenes.difference(level, shownNeck(sk)) > 1.0f);
            head.animateRotation = head.setupRotation;
            float left = HeadTurnScenes.difference(level, shownNeck(sk));
            assertTrue("the slider still moves the neck by " + left, left <= 0.01f);
        });
    }

    /** The vertices of the neck as shown, with bones and warps. */
    private static float[] shownNeck(SkeletonModel sk) {
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
        return HeadTurnScenes.bend(sk, "목", HeadTurnScenes.art(sk.findSlot("목"), world), world);
    }

    @Test(timeout = 60000)
    public void aNeckWithItsOwnWeightsKeepsThem() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.SECOND);
            HeadTurnScenes.build(sk, 30);
            MeshAttachmentModel mesh = neckMesh(sk);
            mesh.clearWeights();
            mesh.setDeformEnabled(true);
            mesh.weights.addBone(sk.bones.first(), 0.0f, false);
            mesh.updateAttachment();
            List<String> bones = weightBones(mesh);
            List<String> values = weightValues(mesh);

            HeadTurnRigBuilder.Report report = HeadTurnScenes.build(sk, 30);

            assertSame("the mesh of the neck", mesh, neckMesh(sk));
            assertTrue("the neck is still weighted", mesh.weighted);
            assertEquals("bones of the weights", bones, weightBones(mesh));
            assertEquals("values of the weights", values, weightValues(mesh));
            assertEquals("anchor of the neck", sk.findSlot("목").bone.name,
                    WarpDeformerManager.get("headturn_" + sk.name + "_neck").anchorBone);
            assertTrue("a note says that the neck does not tilt: " + report.notes(), report.notes().contains(
                    "'목' has weights of its own or is a linked mesh: the neck does not tilt with the head"));
        });
    }

    // ------------------------------------------------------------------ undo

    private record Rig(int bones, int meshes, int warps, int bindings) {
        static Rig of(SkeletonModel sk) {
            return new Rig(sk.bones.size, HeadTurnScenes.meshes(sk), WarpDeformerManager.all().size(), PuppetRigManager.allBindings().size());
        }
    }

    private static float[] facePointsAt(SkeletonModel sk, float x) {
        HeadTurnScenes.pose(sk, x, 0, 0);
        return HeadTurnScenes.faceWarp(sk).controlPoints.clone();
    }

    @Test(timeout = 60000)
    public void undoAndRedoStepThroughTwoHeadTurns() throws Exception {
        HeadTurnScenes.isolatedWithUndo(ws -> {
            SkeletonModel sk = HeadTurnScenes.loadIntoEditor(ws, HeadTurnScenes.SECOND);
            Map<String, float[]> place = HeadTurnScenes.corners(sk);
            Rig none = Rig.of(sk);
            assertEquals("meshes before", 0, none.meshes());
            HeadTurnScenes.build(sk, 30);
            Rig narrow = Rig.of(sk);
            float[] narrowLeft = facePointsAt(sk, -20), narrowRight = facePointsAt(sk, 20);
            HeadTurnScenes.build(sk, 45);
            Rig wide = Rig.of(sk);
            float[] wideLeft = facePointsAt(sk, -20), wideRight = facePointsAt(sk, 20);
            assertTrue("the two settings differ", HeadTurnScenes.difference(narrowLeft, wideLeft) > 1.0f);
            assertTrue("warps and bindings were made", narrow.warps() > 0 && narrow.bindings() > 0 && narrow.meshes() > 0);
            assertEquals("the second head turn replaces the first", narrow, wide);

            // The parameter has moved since the first head turn was made: undo has to show it at the value of now.
            PuppetRigManager.setParameterValue("ParamAngleX", -20);
            UndoManager.undo();
            assertStep("undo", sk, narrow, narrowLeft, place);
            UndoManager.undo();
            assertStep("undo twice", sk, none, null, place);
            PuppetRigManager.setParameterValue("ParamAngleX", 20);
            UndoManager.redo();
            assertStep("redo", sk, narrow, narrowRight, place);
            PuppetRigManager.setParameterValue("ParamAngleX", -20);
            UndoManager.redo();
            assertStep("redo twice", sk, wide, wideLeft, place);
            assertTrue("the warp depends on the parameter", HeadTurnScenes.difference(wideLeft, wideRight) > 1.0f);
        });
    }

    @Test(timeout = 60000)
    public void undoTakesBackTheWeightsOfTheNeck() throws Exception {
        HeadTurnScenes.isolatedWithUndo(ws -> {
            SkeletonModel sk = HeadTurnScenes.loadIntoEditor(ws, HeadTurnScenes.SECOND);
            String head = HeadTurnScenes.build(sk, 30).headBone();
            float[] place = HeadTurnScenes.art(sk.findSlot("목"), new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP));
            UndoManager.beginGroup();
            neckMesh(sk).clearWeights();
            UndoManager.commitGroup();
            assertFalse("the neck has no weights before", neckMesh(sk).weighted);
            HeadTurnScenes.build(sk, 30);
            assertTrue("the neck is weighted", neckMesh(sk).weighted);

            UndoManager.undo();
            MeshAttachmentModel mesh = neckMesh(sk);
            assertFalse("weighted after undo", mesh.weighted);
            assertEquals("bones after undo", 1, mesh.weights.bones.size);
            assertEquals("vertices with weights after undo", mesh.vertices.size / 2, mesh.weights.weights.size);
            for (WeightedVertexData data : mesh.weights.weights) {
                assertEquals("shares of a vertex after undo", 1, data.floatItems.size);
            }

            UndoManager.redo();
            mesh = neckMesh(sk);
            assertTrue("weighted after redo", mesh.weighted);
            assertEquals("bones after redo", List.of(sk.findSlot("목").bone.name, head), weightBones(mesh));
            float moved = HeadTurnScenes.difference(place,
                    HeadTurnScenes.art(sk.findSlot("목"), new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP)));
            assertTrue("the neck moved " + moved, moved <= 0.01f);
        });
    }

    private static void assertStep(String what, SkeletonModel sk, Rig rig, float[] facePoints, Map<String, float[]> place) {
        assertEquals(what, rig, Rig.of(sk));
        WarpDeformer face = HeadTurnScenes.faceWarp(sk);
        if (facePoints == null) {
            assertNull(what + ": face warp", face);
        } else {
            float difference = HeadTurnScenes.difference(facePoints, face.controlPoints);
            assertTrue(what + ": face warp is off by " + difference, difference <= 0.01f);
        }
        float moved = HeadTurnScenes.largestMove(place, HeadTurnScenes.corners(sk));
        assertTrue(what + ": art moved " + moved, moved <= MOVE_TOLERANCE);
    }

    // ------------------------------------------------------------------ meshes

    @Test(timeout = 60000)
    public void onlyPlainRectanglesBecomeGrids() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.FIRST);
            sk.setToSetupPose();
            sk.updateWorldTransform();
            MeshAttachmentModel plain = replace(sk, "face", rectangle(sk, "face"));
            MeshAttachmentModel dense = replace(sk, "hair_front", GridMeshConverter.toGrid(sk.findSlot("hair_front").activeAttachment, 40));
            MeshAttachmentModel weighted = rectangle(sk, "mouth");
            weighted.weights.addBone(sk.bones.first(), 0.0f, false);
            weighted.weighted = true;
            replace(sk, "mouth", weighted);
            assertEquals("vertices of the plain mesh", 4, plain.vertices.size / 2);
            assertEquals("vertices of the weighted mesh", 4, weighted.vertices.size / 2);
            int denseVertices = dense.vertices.size / 2;
            assertTrue("the dense mesh has more", denseVertices > 4);
            Map<String, float[]> before = HeadTurnScenes.corners(sk);

            HeadTurnScenes.build(sk, 30);

            AttachmentModel face = sk.findSlot("face").activeAttachment;
            assertTrue("the plain mesh is a grid now", face != plain && face instanceof MeshAttachmentModel m && m.vertices.size / 2 >= 49);
            assertSame("the dense mesh", dense, sk.findSlot("hair_front").activeAttachment);
            assertEquals("vertices of the dense mesh", denseVertices, dense.vertices.size / 2);
            assertSame("the weighted mesh", weighted, sk.findSlot("mouth").activeAttachment);
            assertEquals("vertices of the weighted mesh after", 4, weighted.vertices.size / 2);
            assertTrue("the weighted mesh is still weighted", weighted.weighted);
            float moved = HeadTurnScenes.largestMove(before, HeadTurnScenes.corners(sk));
            assertTrue("art moved " + moved, moved <= MOVE_TOLERANCE);
        });
    }

    private static MeshAttachmentModel rectangle(SkeletonModel sk, String slot) {
        RegionAttachmentModel region = (RegionAttachmentModel) sk.findSlot(slot).activeAttachment;
        region.updateAttachment();
        return new MeshAttachmentModel(region);
    }

    private static MeshAttachmentModel replace(SkeletonModel sk, String slot, MeshAttachmentModel mesh) {
        sk.replaceAttachment(sk.findSlot(slot).activeAttachment, mesh);
        sk.findSlot(slot).syncRuntimeSlot();
        assertSame("attachment of " + slot, mesh, sk.findSlot(slot).activeAttachment);
        return mesh;
    }
}
