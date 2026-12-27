package org.rigflow.editor.puppet;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.SelectableModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.test.Test;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertNull;
import static org.rigflow.test.Assert.assertTrue;

/** What is saved of a head turn, and that it follows the names of the skeleton. */
public final class HeadTurnPersistenceTest {
    private static final float[] KNOTS = { -30, 0, 30 };
    private static final int[][] POSES = { { 0, 0, 0 }, { 30, 0, 30 }, { -30, 30, -30 } };

    /** A 2 x 2 warp made by hand and its binding, without a generator, on the head angles. */
    private static ParameterBinding addHandMade(SkeletonModel sk) {
        WarpDeformerManager.addOrUpdate(WarpDeformer.createUniform("hand", "hand", sk.name, 2, 2, 0, 0, 100, 100, List.of("body")));
        ParameterBinding b = new ParameterBinding("hand", ParameterBinding.TargetKind.WARP_DEFORMER, "hand",
                List.of("ParamAngleX", "ParamAngleY"), List.of(KNOTS, KNOTS), 2, 2, false);
        b.setKeyform(warpPose(-7), 0, 1);
        b.setKeyform(warpPose(5), 2, 1);
        b.setKeyform(warpPose(3), 1, 2);
        PuppetRigManager.addBinding(b);
        return b;
    }

    private static KeyformPose warpPose(float offset) {
        float[] deltas = new float[8];
        Arrays.fill(deltas, offset);
        return new KeyformPose(0, 0, 0, 0, 0, 0, deltas);
    }

    // ------------------------------------------------------------------ JSON

    @Test
    public void warpJsonKeepsTheAnchor() {
        WarpDeformer warp = WarpDeformer.createUniform("w", "w", "sk", 3, 3, 0, 0, 100, 100, List.of("face"));
        String plain = warp.toJson();
        assertFalse("no anchor fields without an anchor", plain.contains("anchorBone") || plain.contains("anchorRest"));
        WarpDeformer old = WarpDeformer.fromJson(plain);
        assertNull("anchor bone of a file without one", old.anchorBone);
        assertNull("anchor matrix of a file without one", old.anchorRest);
        assertEquals("slots of a file without an anchor", List.of("face"), old.targetSlotNames);

        float[] matrix = { 0.5f, -0.25f, 0.25f, 0.5f, 12.5f, -340.75f };
        warp.setAnchor("머리 \"본\"", matrix);
        WarpDeformer read = WarpDeformer.fromJson(warp.toJson());
        assertEquals("anchor bone", "머리 \"본\"", read.anchorBone);
        assertTrue("anchor matrix " + Arrays.toString(read.anchorRest), Arrays.equals(matrix, read.anchorRest));
    }

    @Test
    public void bindingJsonKeepsTheGenerator() {
        ParameterBinding b = new ParameterBinding("b", ParameterBinding.TargetKind.BONE, "head", List.of("ParamAngleZ"), List.of(KNOTS), 0, 0, false);
        b.setKeyform(new KeyformPose(1, 2, 3, 0, 0, 0, null), 2);
        assertFalse("no generator field without a generator", b.toJson().contains("generator"));
        ParameterBinding old = ParameterBinding.fromJson(b.toJson());
        assertNull("generator of a file without one", old.generator);
        assertEquals("rotation of a file without a generator", 3.0f, old.getKeyform(2).dRotation());

        b.generator = HeadTurnRigBuilder.GENERATOR;
        assertEquals("generator", HeadTurnRigBuilder.GENERATOR, ParameterBinding.fromJson(b.toJson()).generator);
    }

    @Test(timeout = 60000)
    public void aTurnedHeadIsLoadedFacingFront() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.FIRST);
            HeadTurnScenes.build(sk, 30);
            addHandMade(sk);
            HeadTurnScenes.pose(sk, 30, 0, 0);
            float[] hand = WarpDeformerManager.get("hand").controlPoints.clone();
            WarpDeformer face = HeadTurnScenes.faceWarp(sk);
            assertTrue("the face is turned", HeadTurnScenes.difference(face.controlPoints, HeadTurnScenes.restGrid(face)) > 10.0f);
            int warps = WarpDeformerManager.all().size();

            ProjectSidecarStore.applyJson(ProjectSidecarStore.captureCurrentJson());

            assertEquals("warps after loading", warps, WarpDeformerManager.all().size());
            for (WarpDeformer warp : WarpDeformerManager.all()) {
                if (warp.id.equals("hand")) continue;
                float off = HeadTurnScenes.difference(warp.controlPoints, HeadTurnScenes.restGrid(warp));
                assertTrue(warp.id + " is off the front view by " + off, off <= 0.01f);
            }
            WarpDeformer loaded = WarpDeformerManager.get("hand");
            assertTrue("the warp made by hand keeps its saved points", Arrays.equals(hand, loaded.controlPoints));
            assertTrue("which are bent", HeadTurnScenes.difference(hand, HeadTurnScenes.restGrid(loaded)) > 1.0f);
        });
    }

    // ------------------------------------------------------------------ the buttons for keyforms made by hand

    @Test(timeout = 60000)
    public void cornerSynthesisAndReflectionLeaveGeneratedKeyformsAlone() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.FIRST);
            HeadTurnScenes.build(sk, 30);
            ParameterBinding hand = addHandMade(sk);
            Map<String, String> before = generated();
            assertTrue("there are generated bindings", !before.isEmpty());

            assertEquals("corners made", 4, PuppetRigManager.synthesizeAllCorners());
            assertEquals("generated keyforms after the corners", before, generated());
            assertOffset("corner is the sum of both sides", 5 + 3, hand.getKeyform(2, 2));
            assertOffset("corner is the sum of both sides", -7 + 3, hand.getKeyform(0, 2));

            assertTrue("keyforms reflected", PuppetRigManager.reflectAllHorizontal() > 0);
            assertEquals("generated keyforms after the reflection", before, generated());
            assertEquals("the right side mirrors the left", 7.0f, hand.getKeyform(2, 1).warpDeltaControlPoints()[0]);
            assertEquals("the height is kept", -7.0f, hand.getKeyform(2, 1).warpDeltaControlPoints()[1]);
        });
    }

    private static void assertOffset(String what, float expected, KeyformPose pose) {
        for (float d : pose.warpDeltaControlPoints()) assertEquals(what, expected, d);
    }

    private static Map<String, String> generated() {
        Map<String, String> out = new LinkedHashMap<>();
        for (ParameterBinding b : PuppetRigManager.allBindings()) {
            if (b.generator != null) out.put(b.id, b.toJson());
        }
        return out;
    }

    // ------------------------------------------------------------------ names

    /** Renames items in one undo step, as the rename dialogs do. */
    private static void rename(Map<? extends SelectableModel, String> newNames) {
        Map<SelectableModel, String> oldNames = new IdentityHashMap<>();
        UndoManager.beginGroup();
        for (Map.Entry<? extends SelectableModel, String> e : newNames.entrySet()) {
            UndoManager.record(e.getKey());
            oldNames.put(e.getKey(), e.getKey().getItemName());
            e.getKey().setItemName(e.getValue(), false);
        }
        RigNameLink.follow(oldNames);
        UndoManager.commitGroup();
    }

    private static void assertNames(String what, String skeleton, String headBone, String faceSlot) {
        int anchoredToHead = 0, withFace = 0, warps = 0;
        for (WarpDeformer d : WarpDeformerManager.all()) {
            warps++;
            assertEquals(what + ": skeleton of " + d.id, skeleton, d.skeletonName);
            if (d.anchorBone.equals(headBone)) anchoredToHead++;
            if (d.targetSlotNames.contains(faceSlot)) withFace++;
        }
        assertEquals(what + ": warps anchored to " + headBone, warps, anchoredToHead);
        assertEquals(what + ": warps of " + faceSlot, 1, withFace);
        int tilt = 0, opacity = 0;
        for (ParameterBinding b : PuppetRigManager.allBindings()) {
            if (b.targetKind == ParameterBinding.TargetKind.BONE && b.targetId.equals(headBone)) tilt++;
            if (b.targetKind == ParameterBinding.TargetKind.SLOT_OPACITY && b.targetId.equals(faceSlot)) opacity++;
        }
        assertEquals(what + ": tilt of " + headBone, 1, tilt);
        assertEquals(what + ": opacity of " + faceSlot, 1, opacity);
    }

    @Test(timeout = 60000)
    public void warpsAndBindingsFollowRenamesAndUndo() throws Exception {
        HeadTurnScenes.isolatedWithUndo(ws -> {
            SkeletonModel sk = HeadTurnScenes.loadIntoEditor(ws, HeadTurnScenes.FIRST);
            String head = HeadTurnScenes.build(sk, 30).headBone();
            PuppetRigManager.addBinding(new ParameterBinding("fade", ParameterBinding.TargetKind.SLOT_OPACITY, "face",
                    List.of("ParamAngleX"), List.of(KNOTS), 0, 0, false));
            assertNames("before", "avatar", head, "face");

            rename(Map.of(sk, "hero"));
            assertNames("skeleton renamed", "hero", head, "face");
            rename(Map.of(sk.findBone(head), "skull"));
            assertNames("bone renamed", "hero", "skull", "face");
            rename(Map.of(sk.findSlot("face"), "skin"));
            assertNames("slot renamed", "hero", "skull", "skin");

            UndoManager.undo();
            assertNotNull("the slot has its old name", sk.findSlot("face"));
            assertNames("undo of the slot", "hero", "skull", "face");
            UndoManager.undo();
            assertNames("undo of the bone", "hero", head, "face");
            UndoManager.undo();
            assertEquals("the skeleton has its old name", "avatar", sk.name);
            assertNames("undo of the skeleton", "avatar", head, "face");
            UndoManager.redo();
            assertNames("redo of the skeleton", "hero", head, "face");
            UndoManager.redo();
            assertNames("redo of the bone", "hero", "skull", "face");
            UndoManager.redo();
            assertNames("redo of the slot", "hero", "skull", "skin");
        });
    }

    @Test(timeout = 60000)
    public void allBindingsOfASlotFollowItsName() throws Exception {
        HeadTurnScenes.isolatedWithUndo(ws -> {
            SkeletonModel sk = HeadTurnScenes.loadIntoEditor(ws, HeadTurnScenes.FIRST);
            List<ParameterBinding.TargetKind> kinds = List.of(ParameterBinding.TargetKind.SLOT_OPACITY,
                    ParameterBinding.TargetKind.MESH_VERTICES, ParameterBinding.TargetKind.SLOT_DRAW_ORDER);
            for (ParameterBinding.TargetKind kind : kinds) {
                for (String slot : List.of("face", "mouth")) {
                    PuppetRigManager.addBinding(new ParameterBinding(kind + " of " + slot, kind, slot,
                            List.of("ParamAngleX"), List.of(KNOTS), 0, 0, false));
                }
            }
            // A bone may have the name of the slot.
            PuppetRigManager.addBinding(new ParameterBinding("bone", ParameterBinding.TargetKind.BONE, "face",
                    List.of("ParamAngleX"), List.of(KNOTS), 0, 0, false));
            assertSlotTargets("before", kinds, "face");
            rename(Map.of(sk.findSlot("face"), "skin"));
            assertSlotTargets("renamed", kinds, "skin");
            UndoManager.undo();
            assertSlotTargets("undone", kinds, "face");
            UndoManager.redo();
            assertSlotTargets("redone", kinds, "skin");
        });
    }

    private static void assertSlotTargets(String what, List<ParameterBinding.TargetKind> kinds, String face) {
        Map<String, String> expected = new LinkedHashMap<>();
        for (ParameterBinding.TargetKind kind : kinds) {
            expected.put(kind + " of face", face);
            expected.put(kind + " of mouth", "mouth");
        }
        expected.put("bone", "face");
        Map<String, String> actual = new LinkedHashMap<>();
        for (ParameterBinding b : PuppetRigManager.allBindings()) actual.put(b.id, b.targetId);
        assertEquals(what + ": targets", expected, actual);
    }

    @Test(timeout = 60000)
    public void aRenamedHeadBoneIsUsedAgain() throws Exception {
        for (boolean template : new boolean[] { false, true }) {
            HeadTurnScenes.isolated(ws -> {
                String what = template ? "after the template" : "without a template";
                AgentSession session = new AgentSession(ws);
                SkeletonModel sk = HeadTurnScenes.load(session, ws, HeadTurnScenes.SECOND);
                if (template) HeadTurnScenes.call(session, "rig.apply_template", "{\"template\":\"VTUBER_BUST_25D\"}");
                String head = HeadTurnScenes.build(sk, 30).headBone();
                int bones = sk.bones.size;
                Map<String, float[]> place = HeadTurnScenes.corners(sk);

                rename(Map.of(sk.findBone(head), "skull"));
                rename(Map.of(sk, "hero"));
                assertSkullIsUsed(what, sk, HeadTurnScenes.build(sk, 30), bones, place);
                if (template) return;

                HeadTurnScenes.call(session, "project.save", "{\"path\":\"renamed.rigflow\"}");
                AgentSession later = new AgentSession(ws);
                HeadTurnScenes.call(later, "project.open", "{\"path\":\"renamed.rigflow\"}");
                SkeletonModel opened = later.ensureActiveSkeleton("hero");
                assertTrue("the opened skeleton is another object", opened != sk);
                assertSkullIsUsed("opened again", opened, HeadTurnScenes.build(opened, 30), bones, place);
            });
        }
    }

    private static void assertSkullIsUsed(String what, SkeletonModel sk, HeadTurnRigBuilder.Report report, int bones, Map<String, float[]> place) {
        assertFalse(what + ": a head bone was made", report.headBoneCreated());
        assertEquals(what + ": head bone", "skull", report.headBone());
        assertEquals(what + ": bones", bones, sk.bones.size);
        assertTrue(what + ": there are warps", !WarpDeformerManager.all().isEmpty());
        for (WarpDeformer d : WarpDeformerManager.all()) {
            assertEquals(what + ": anchor of " + d.id, "skull", d.anchorBone);
            assertEquals(what + ": skeleton of " + d.id, "hero", d.skeletonName);
        }
        List<String> tilted = PuppetRigManager.allBindings().stream()
                .filter(b -> b.targetKind == ParameterBinding.TargetKind.BONE && HeadTurnRigBuilder.GENERATOR.equals(b.generator))
                .map(b -> b.targetId).toList();
        assertEquals(what + ": bones that the head turn tilts", List.of("skull"), tilted);
        SlotModel neck = sk.findSlot("목");
        List<String> weights = new ArrayList<>();
        for (BoneModel bone : ((MeshAttachmentModel) neck.activeAttachment).weights.bones) weights.add(bone.name);
        assertEquals(what + ": bones of the neck", List.of(neck.bone.name, "skull"), weights);
        assertTrue(what + ": the neck tilts: " + report.notes(), report.notes().stream().noneMatch(n -> n.contains("weights of its own")));
        float moved = HeadTurnScenes.largestMove(place, HeadTurnScenes.corners(sk));
        assertTrue(what + ": art moved " + moved, moved <= 0.05f);
    }

    @Test(timeout = 60000)
    public void renamingAHeadBoneLeavesTheOtherSkeletonAlone() throws Exception {
        HeadTurnScenes.isolatedWithUndo(ws -> {
            SkeletonModel a = HeadTurnScenes.loadIntoEditor(ws, HeadTurnScenes.SECOND);
            SkeletonModel b = a.project.addSkeleton("other");
            HeadTurnScenes.importInto(b, Files.createTempDirectory(ws, "layers"), HeadTurnScenes.FIRST);
            // Before the tilts, which set the same bone after it.
            PuppetRigManager.addBinding(new ParameterBinding("byHand", ParameterBinding.TargetKind.BONE, "head_pivot",
                    List.of("ParamBodyAngleX"), List.of(KNOTS), 0, 0, false));
            assertEquals("head bone of the first skeleton", "head_pivot", HeadTurnScenes.build(a, 45).headBone());
            assertEquals("head bone of the second skeleton", "head_pivot", HeadTurnScenes.build(b, 30).headBone());
            UndoManager.clearHistory();
            TwoHeads heads = new TwoHeads(a, b, a.bones.size, shapes(a), shapes(b));
            heads.check("before", "head_pivot");

            rename(Map.of(a.findBone("head_pivot"), "skull"));
            heads.check("renamed", "skull");
            HeadTurnScenes.build(a, 45);
            heads.check("first skeleton made again", "skull");
            HeadTurnScenes.build(b, 30);
            heads.check("second skeleton made again", "skull");
            for (int i = 0; i < 3; i++) UndoManager.undo();
            heads.check("undone", "head_pivot");
            for (int i = 0; i < 3; i++) UndoManager.redo();
            heads.check("redone", "skull");
        });
    }

    /** Two skeletons of one project with a head turn each, and what they looked like at first. */
    private record TwoHeads(SkeletonModel a, SkeletonModel b, int bonesOfA, Map<String, float[]> shapesOfA, Map<String, float[]> shapesOfB) {
        void check(String what, String headOfA) {
            assertNotNull(what + ": head bone of the first skeleton", this.a.findBone(headOfA));
            assertNotNull(what + ": head bone of the second skeleton", this.b.findBone("head_pivot"));
            assertEquals(what + ": bones of the first skeleton", this.bonesOfA, this.a.bones.size);
            Map<String, String> tilted = new LinkedHashMap<>();
            for (ParameterBinding binding : PuppetRigManager.allBindings()) {
                if (binding.targetKind != ParameterBinding.TargetKind.BONE) continue;
                String owner = binding.id.equals("byHand") ? "byHand" : PuppetRigManager.skeletonOfTilt(binding);
                assertNull(what + ": another tilt of " + owner, tilted.put(owner, binding.targetId));
            }
            assertEquals(what + ": tilted bones", Map.of(this.a.name, headOfA, this.b.name, "head_pivot", "byHand", "head_pivot"), tilted);
            assertSameShapes(what + ", first skeleton", this.shapesOfA, shapes(this.a));
            assertSameShapes(what + ", second skeleton", this.shapesOfB, shapes(this.b));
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

    @Test(timeout = 60000)
    public void namesPassedOnAtOnceDoNotMix() throws Exception {
        HeadTurnScenes.isolatedWithUndo(ws -> {
            SkeletonModel sk = HeadTurnScenes.loadIntoEditor(ws, HeadTurnScenes.FIRST);
            SlotModel a = sk.findSlot("eye_L"), b = sk.findSlot("eye_R");
            WarpDeformerManager.addOrUpdate(WarpDeformer.createUniform("first", "first", sk.name, 2, 2, 0, 0, 10, 10, List.of("eye_L")));
            WarpDeformerManager.addOrUpdate(WarpDeformer.createUniform("second", "second", sk.name, 2, 2, 0, 0, 10, 10, List.of("eye_R")));
            WarpDeformerManager.addOrUpdate(WarpDeformer.createUniform("both", "both", sk.name, 2, 2, 0, 0, 10, 10, List.of("eye_L", "eye_R")));

            Map<SelectableModel, String> names = new LinkedHashMap<>();
            names.put(a, "eye_R");
            names.put(b, "eye_far");
            rename(names);
            assertTargets("renamed", "eye_R", "eye_far");
            UndoManager.undo();
            assertTargets("undo", "eye_L", "eye_R");
            UndoManager.redo();
            assertTargets("redo", "eye_R", "eye_far");
        });
    }

    private static void assertTargets(String what, String first, String second) {
        assertEquals(what + ": first", List.of(first), WarpDeformerManager.get("first").targetSlotNames);
        assertEquals(what + ": second", List.of(second), WarpDeformerManager.get("second").targetSlotNames);
        assertEquals(what + ": both", List.of(first, second), WarpDeformerManager.get("both").targetSlotNames);
    }

    // ------------------------------------------------------------------ projects that take turns

    @Test(timeout = 60000)
    public void aProjectThatIsNotActiveIsSavedWithItsOwnRig() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession one = new AgentSession(ws);
            HeadTurnScenes.build(HeadTurnScenes.load(one, ws, HeadTurnScenes.FIRST), 30);
            String handedOver = ProjectSidecarStore.captureCurrentJson();

            AgentSession two = new AgentSession(ws);
            HeadTurnScenes.build(HeadTurnScenes.load(two, ws, HeadTurnScenes.SECOND), 45);
            String active = ProjectSidecarStore.captureCurrentJson();
            assertFalse("the first project is not active", ProjectSidecarStore.isSidecarOwnedBy(one.project()));

            Path file = ws.resolve("one.rigflow");
            assertTrue("sidecar written", ProjectSidecarStore.saveSidecarFor(one.project(), new FileHandle(file.toFile())));
            String saved = Files.readString(Path.of(file + ProjectSidecarStore.SIDECAR_SUFFIX), StandardCharsets.UTF_8);
            assertEquals("saved sidecar", handedOver, saved);
            assertTrue("the saved sidecar has warps", new JsonReader().parse(saved).get("warps").size > 0);
            assertEquals("the active project is untouched", active, ProjectSidecarStore.captureCurrentJson());
        });
    }

    @Test(timeout = 60000)
    public void openingAFileKeepsTheUnsavedRigOfTheProjectBefore() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession one = new AgentSession(ws);
            SkeletonModel sk = HeadTurnScenes.load(one, ws, HeadTurnScenes.FIRST);
            HeadTurnScenes.build(sk, 30);
            HeadTurnScenes.call(one, "project.save", "{\"path\":\"one.rigflow\"}");
            PuppetRigManager.addBinding(new ParameterBinding("added", ParameterBinding.TargetKind.SLOT_OPACITY, "face",
                    List.of("ParamAngleX"), List.of(KNOTS), 0, 0, false));
            String unsaved = ProjectSidecarStore.captureCurrentJson();

            AgentSession two = new AgentSession(ws);
            HeadTurnScenes.call(two, "project.open", "{\"path\":\"one.rigflow\"}");
            assertTrue("the second session has the saved rig", HeadTurnScenes.faceWarp(sk) != null);
            assertFalse("without the binding added later", hasBinding("added"));

            ProjectSidecarStore.claimFor(one.project());
            assertTrue("the added binding is still there", hasBinding("added"));
            assertEquals("rig of the first project", unsaved, ProjectSidecarStore.captureCurrentJson());
        });
    }

    private static boolean hasBinding(String id) {
        return PuppetRigManager.allBindings().stream().anyMatch(b -> b.id.equals(id));
    }
}
