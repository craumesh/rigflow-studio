package org.rigflow.editor.puppet;

import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.test.Test;
import java.nio.file.Files;
import java.util.List;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/** Several parameter bindings on one target. */
public final class BindingSumTest {
    private static final float EPS = 1.0E-4f;

    private static ParameterBinding binding(String id, ParameterBinding.TargetKind kind, String target, String param, KeyformPose atOne) {
        ParameterBinding b = new ParameterBinding(id, kind, target, List.of(param), List.of(new float[] { 0, 1 }), 2, 2, false);
        b.setKeyform(atOne, 1);
        return b;
    }

    private static void near(String what, float expected, float actual) {
        assertTrue(what + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= EPS);
    }

    private static long count(String id) {
        return PuppetRigManager.allBindings().stream().filter(b -> b.id.equals(id)).count();
    }

    @Test(timeout = 20000)
    public void bindingsOfOneTargetAddUp() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = new SkeletonModel();
            sk.name = "sum";
            BoneModel head = new BoneModel();
            head.skeleton = sk;
            head.name = "head";
            head.setupX = 100;
            head.setupY = 200;
            head.setupRotation = 10;
            head.setupScaleX = 1.5f;
            sk.bones.add(head);
            SlotModel face = new SlotModel();
            face.skeleton = sk;
            face.name = "face";
            face.bone = head;
            face.setupColor.a = 0.1f;
            sk.slots.add(face);
            WarpDeformer warp = WarpDeformer.createUniform("warp", "warp", "sum", 2, 2, 0, 0, 10, 10, List.of("face"));
            float[] rest = warp.controlPoints.clone();
            WarpDeformerManager.addOrUpdate(warp);

            PuppetRigManager.addBinding(binding("bone1", ParameterBinding.TargetKind.BONE, "head", "A", new KeyformPose(3, 5, 7, 0.1f, 0.2f, 0, null)));
            PuppetRigManager.addBinding(binding("bone2", ParameterBinding.TargetKind.BONE, "head", "B", new KeyformPose(20, -40, 60, 0.3f, 0.4f, 0, null)));
            PuppetRigManager.addBinding(binding("fade1", ParameterBinding.TargetKind.SLOT_OPACITY, "face", "A", new KeyformPose(0, 0, 0, 0, 0, 0.2f, null)));
            PuppetRigManager.addBinding(binding("fade2", ParameterBinding.TargetKind.SLOT_OPACITY, "face", "B", new KeyformPose(0, 0, 0, 0, 0, 0.6f, null)));
            PuppetRigManager.addBinding(binding("bend1", ParameterBinding.TargetKind.WARP_DEFORMER, "warp", "A",
                    new KeyformPose(0, 0, 0, 0, 0, 0, new float[] { 1, 2, 3, 4, 5, 6, 7, 8 })));
            PuppetRigManager.addBinding(binding("bend2", ParameterBinding.TargetKind.WARP_DEFORMER, "warp", "B",
                    new KeyformPose(0, 0, 0, 0, 0, 0, new float[] { 10, 20, 30, 40, 50, 60, 70, 80 })));
            // A moves all the way and B half of it.
            PuppetRigManager.setParameterValue("A", 1);
            PuppetRigManager.setParameterValue("B", 0.5f);
            for (int time = 1; time <= 2; time++) {
                PuppetRigManager.evaluateAndApply(sk);
                String what = "evaluated " + time + " times: ";
                near(what + "x", 100 + 3 + 10, head.animateX);
                near(what + "y", 200 + 5 - 20, head.animateY);
                near(what + "rotation", 10 + 7 + 30, head.animateRotation);
                near(what + "scale x", 1.5f + 0.1f + 0.15f, head.animateScaleX);
                near(what + "scale y", 1 + 0.2f + 0.2f, head.animateScaleY);
                near(what + "opacity", 0.1f + 0.2f + 0.3f, face.animateColor.a);
                for (int i = 0; i < rest.length; i++) near(what + "control value " + i, rest[i] + (i + 1) * 6, warp.controlPoints[i]);
            }
        });
    }

    @Test(timeout = 20000)
    public void importingTheSameBindingsAgainReplacesThoseWithAnId() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            KeyformPose pose = new KeyformPose(1, 0, 0, 0, 0, 0, null);
            String named = binding("named", ParameterBinding.TargetKind.BONE, "head", "A", pose).toJson();
            String first = binding("", ParameterBinding.TargetKind.BONE, "head", "A", pose).toJson();
            String second = binding("", ParameterBinding.TargetKind.BONE, "body", "A", pose).toJson();
            String json = "{\"parameters\":[],\"bindings\":[" + String.join(",", named, first, second) + "]}";
            assertEquals("bindings read", 3, PuppetRigManager.importJson(json));
            assertEquals("bindings with the id", 1, count("named"));
            assertEquals("bindings without an id", 2, count(""));
            PuppetRigManager.importJson(json);
            assertEquals("bindings with the id, read twice", 1, count("named"));
            assertEquals("no binding without an id is removed", 4, count(""));
        });
    }

    @Test(timeout = 60000)
    public void aHeadTiltsInItsOwnSkeletonOnly() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel a = HeadTurnScenes.load(ws, HeadTurnScenes.SECOND);
            SkeletonModel b = a.project.addSkeleton("other");
            HeadTurnScenes.importInto(b, Files.createTempDirectory(ws, "layers"), HeadTurnScenes.FIRST);
            BoneModel headA = a.findBone(HeadTurnScenes.build(a, 45).headBone());
            HeadTurnScenes.pose(a, 0, 0, 30);
            float tilt = headA.animateRotation - headA.setupRotation;
            assertTrue("the first head tilts: " + tilt, Math.abs(tilt) > 1);

            BoneModel headB = b.findBone(HeadTurnScenes.build(b, 30).headBone());
            assertEquals("both heads have the same name", headA.name, headB.name);
            HeadTurnScenes.pose(a, 0, 0, 30);
            near("tilt of the first head with a second one", tilt, headA.animateRotation - headA.setupRotation);
            HeadTurnScenes.pose(b, 0, 0, 30);
            float tiltB = headB.animateRotation - headB.setupRotation;
            assertTrue("the second head tilts: " + tiltB, Math.abs(tiltB) > 1);

            // Without a tilt of its own, the second head does not get the one of the first.
            PuppetRigManager.removeBindings(p -> b.name.equals(PuppetRigManager.skeletonOfTilt(p)));
            headB.animateRotation = headB.setupRotation;
            PuppetRigManager.evaluateAndApply(b);
            near("tilt of the second head without its binding", 0, headB.animateRotation - headB.setupRotation);
            headA.animateRotation = headA.setupRotation;
            PuppetRigManager.evaluateAndApply(a);
            near("tilt of the first head after that", tilt, headA.animateRotation - headA.setupRotation);
        });
    }
}
