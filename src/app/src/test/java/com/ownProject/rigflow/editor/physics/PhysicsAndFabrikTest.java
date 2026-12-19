package com.ownProject.rigflow.editor.physics;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.lang.reflect.Field;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertNotNull;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for 2D spring physics and FABRIK IK:
 * Verlet/spring-damper 2D physics, deterministic 3+-bone FABRIK IK, volume-preserving
 * squash-and-stretch, JSON config round-trip, and PhysicsBaker keyframe generation/simplification.
 */
public final class PhysicsAndFabrikTest {

    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected <" + expected + "> +/- " + eps + " but was <" + actual + ">",
                Math.abs(expected - actual) <= eps);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static SkeletonData buildChainSkeletonData(int chainCount, float segLength) {
        SkeletonData data = new SkeletonData();
        data.name = "chainRig";
        BoneData root = new BoneData(0, "root", null);
        root.length = 0.0f;
        data.bones.add(root);

        BoneData parent = root;
        for (int i = 0; i < chainCount; i++) {
            BoneData b = new BoneData(i + 1, "link" + i, parent);
            b.x = i == 0 ? 0.0f : segLength;
            b.y = 0.0f;
            b.length = segLength;
            b.scaleX = 1.0f;
            b.scaleY = 1.0f;
            b.transformMode = TransformMode.normal;
            data.bones.add(b);
            parent = b;
        }
        return data;
    }

    @Test(timeout = 120000)
    public void springPhysicsConvergesUnderGravityAndRespectsAngleLimits() {
        SkeletonData data = buildChainSkeletonData(3, 40.0f);
        SpringPhysicsConstraintData physData = new SpringPhysicsConstraintData("hair");
        physData.bones.add(data.findBone("link0"));
        physData.bones.add(data.findBone("link1"));
        physData.bones.add(data.findBone("link2"));
        physData.gravityX = 0.0f;
        physData.gravityY = -600.0f;
        physData.strength = 8.0f;
        physData.damping = 0.35f;
        physData.minAngleDeg = -30.0f;
        physData.maxAngleDeg = 30.0f;
        physData.rotateMix = 1.0f;
        data.physicsConstraints.add(physData);

        Skeleton skeleton = new Skeleton(data);
        skeleton.updateWorldTransform();
        SpringPhysicsConstraint solver = (SpringPhysicsConstraint) skeleton.physicsConstraints.first();
        Bone link0 = skeleton.findBone("link0");
        float restTipY = link0.worldY + link0.c * 40.0f;

        // Repeated updateWorldTransform() without stepPhysics() must not drift.
        for (int i = 0; i < 10; i++) {
            skeleton.updateWorldTransform();
        }
        assertNear("No drift without stepPhysics", 0.0f, solver.getLastAngleOffsetDeg(0), 1.0E-4f);

        for (int i = 0; i < 300; i++) {
            skeleton.stepPhysics(1.0f / 60.0f);
            skeleton.updateWorldTransform();
            for (int j = 0; j < 3; j++) {
                float off = solver.getLastAngleOffsetDeg(j);
                assertTrue("Angle offset must remain finite", Float.isFinite(off));
                assertTrue("Angle clamp violated: " + off, off >= -30.01f && off <= 30.01f);
            }
        }
        float deflectedTipY = link0.worldY + link0.c * 40.0f;
        assertTrue("Gravity should bend horizontal chain downward", deflectedTipY < restTipY - 5.0f);

        skeleton.resetPhysics();
        skeleton.updateWorldTransform();
        assertNear("Reset restores zero angle offset", 0.0f, solver.getLastAngleOffsetDeg(0), 1.0E-4f);
    }

    @Test(timeout = 120000)
    public void springPhysicsInertiaReactsToParentMotionAndSettles() {
        SkeletonData data = buildChainSkeletonData(2, 50.0f);
        SpringPhysicsConstraintData physData = new SpringPhysicsConstraintData("ribbon");
        physData.bones.add(data.findBone("link0"));
        physData.bones.add(data.findBone("link1"));
        physData.inertia = 0.9f;
        physData.gravityY = 0.0f;
        physData.strength = 10.0f;
        physData.damping = 0.45f;
        physData.minAngleDeg = -90.0f;
        physData.maxAngleDeg = 90.0f;
        data.physicsConstraints.add(physData);

        Skeleton skeleton = new Skeleton(data);
        Bone root = skeleton.findBone("root");
        SpringPhysicsConstraint solver = (SpringPhysicsConstraint) skeleton.physicsConstraints.first();
        skeleton.updateWorldTransform();

        // Sharp upward anchor yank should drag the horizontal chain tip downward (negative angle offset).
        root.y = 40.0f;
        skeleton.stepPhysics(1.0f / 60.0f);
        skeleton.updateWorldTransform();
        float peakLag = solver.getLastAngleOffsetDeg(0);
        assertTrue("Upward anchor yank should induce negative inertial lag, got " + peakLag, peakLag < -2.0f);

        for (int i = 0; i < 240; i++) {
            skeleton.stepPhysics(1.0f / 60.0f);
            skeleton.updateWorldTransform();
        }
        float settled = Math.abs(solver.getLastAngleOffsetDeg(0));
        assertTrue("Chain should settle back near rest pose, got " + settled, settled < 2.0f);
    }

    @Test(timeout = 120000)
    public void fabrikIkSolvesThreeAndFiveBoneChainsDeterministically() {
        for (int count : new int[] { 3, 5 }) {
            SkeletonData data = buildChainSkeletonData(count, 40.0f);
            BoneData targetData = new BoneData(data.bones.size, "target", data.findBone("root"));
            targetData.x = 100.0f;
            targetData.y = 0.0f;
            data.bones.add(targetData);

            IkConstraintData ik = new IkConstraintData("fabrik_" + count);
            for (int i = 0; i < count; i++) {
                ik.bones.add(data.findBone("link" + i));
            }
            ik.target = targetData;
            ik.bendDirection = 1;
            ik.mix = 1.0f;
            data.ikConstraints.add(ik);

            Skeleton skeleton = new Skeleton(data);
            Bone target = skeleton.findBone("target");
            Bone last = skeleton.findBone("link" + (count - 1));
            skeleton.updateWorldTransform();

            float tipX = last.worldX + last.a * 40.0f;
            float tipY = last.worldY + last.c * 40.0f;
            float err = (float) Math.hypot(tipX - target.worldX, tipY - target.worldY);
            assertTrue(count + "-bone FABRIK error too large: " + err, err < 0.5f);

            // Verify opposite bend direction mirrors mid-joint Y sign from collinear start.
            Bone mid = skeleton.findBone("link" + (count / 2));
            float posBendY = mid.worldY;
            assertTrue("Collinear bendDirection +1 should arch chain", Math.abs(posBendY) > 1.0f);

            IkConstraint solver = (IkConstraint) skeleton.ikConstraints.first();
            skeleton.setBonesToSetupPose();
            solver.bendDirection = -1;
            target.x = 100.0f;
            target.y = 0.0f;
            skeleton.updateWorldTransform();
            float negBendY = mid.worldY;
            assertTrue("Opposite bendDirection must arch to opposite side", posBendY * negBendY < 0.0f);
        }
    }

    @Test(timeout = 120000)
    public void fabrikAutoSquashAndStretchPreservesVolumeOnUnreachableTarget() {
        SkeletonData data = buildChainSkeletonData(3, 40.0f); // total reach = 120
        BoneData targetData = new BoneData(data.bones.size, "target", data.findBone("root"));
        targetData.x = 180.0f; // 1.5x reach
        targetData.y = 0.0f;
        data.bones.add(targetData);

        IkConstraintData ik = new IkConstraintData("stretch_fabrik");
        ik.bones.add(data.findBone("link0"));
        ik.bones.add(data.findBone("link1"));
        ik.bones.add(data.findBone("link2"));
        ik.target = targetData;
        ik.shouldStretch = true;
        ik.isUniform = false;
        ik.squashStretch = 1.0f;
        ik.mix = 1.0f;
        data.ikConstraints.add(ik);

        Skeleton skeleton = new Skeleton(data);
        skeleton.updateWorldTransform();

        Bone link0 = skeleton.findBone("link0");
        assertTrue("Expected stretch scaleX > 1.4, got " + link0.ascaleX, link0.ascaleX > 1.4f);
        assertTrue("Expected squash scaleY < 0.9, got " + link0.ascaleY, link0.ascaleY < 0.9f);
        float area = link0.ascaleX * link0.ascaleY * link0.ascaleY; // volume-preserving 1/sqrt(sx)
        assertNear("Volume-preserving squash factor should match sx * sy^2 == 1", 1.0f, area, 0.05f);
    }

    @Test(timeout = 120000)
    public void physicsConfigJsonRoundTripAndBakerWritesAndSimplifiesKeys() throws Exception {
        SpringPhysicsManager.clear();
        try {
            SpringPhysicsConfig original = SpringPhysicsConfig.fromPreset(
                    "p1", "bangs_phys", "hero", List.of("b0", "b1", "b2"), SpringPhysicsConfig.Preset.HAIR_BOUNCY);
            String json = SpringPhysicsConfig.toJsonArray(List.of(original));
            List<SpringPhysicsConfig> parsed = SpringPhysicsConfig.fromJsonArray(json);
            assertEquals("JSON round-trip count", 1, parsed.size());
            SpringPhysicsConfig restored = parsed.get(0);
            assertEquals("id", original.id(), restored.id());
            assertEquals("name", original.name(), restored.name());
            assertEquals("bones", original.boneNames(), restored.boneNames());
            assertNear("strength", original.strength(), restored.strength(), 1.0E-4f);
            assertNear("scaleMix", original.scaleMix(), restored.scaleMix(), 1.0E-4f);
            assertEquals("6 presets available", 6, SpringPhysicsConfig.Preset.values().length);

            // Headless bake test using TestFixtures-allocated SkeletonModel with final fields populated.
            SkeletonData sd = buildChainSkeletonData(2, 40.0f);
            Skeleton freshPreview = new Skeleton(sd);
            SkeletonModel skelModel = TestFixtures.allocate(SkeletonModel.class);
            setField(skelModel, "skeletonData", sd);
            setField(skelModel, "previewSkeleton", freshPreview);
            setField(skelModel, "animationState", new com.ownProject.rigflow.editor.preview.PreviewAnimationState());
            skelModel.name = "hero";
            com.ownProject.rigflow.editor.project.Project proj =
                    TestFixtures.allocate(com.ownProject.rigflow.editor.project.Project.class);
            proj.fps = 30.0f;
            skelModel.project = proj;
            skelModel.bones = new Array<>();
            skelModel.slots = new Array<>();
            skelModel.attachments = new Array<>();
            skelModel.animations = new Array<>();

            for (int i = 0; i < sd.bones.size; i++) {
                BoneModel bm = TestFixtures.allocate(BoneModel.class);
                bm.name = sd.bones.get(i).name;
                bm.skeleton = skelModel;
                bm.setupRotation = 0.0f;
                skelModel.bones.add(bm);
            }

            AnimationModel anim = new AnimationModel();
            anim.name = "idle";
            anim.skeleton = skelModel;
            anim.loopEnabled = true;
            skelModel.animations.add(anim);

            SpringPhysicsConfig bakeCfg = SpringPhysicsConfig.fromPreset(
                    "bake1", "hair_bake", "hero", List.of("link0", "link1"), SpringPhysicsConfig.Preset.HAIR_SILKY);
            PhysicsBaker.BakeResult result = PhysicsBaker.bakeToKeyframes(
                    skelModel, anim, List.of(bakeCfg), 0.0f, 30.0f, 1.0f, 0.35f, false);

            assertEquals("Should bake both chain bones", 2, result.bonesBaked());
            assertEquals("31 frames x 2 bones = 62 raw keys", 62, result.keysWritten());
            assertTrue("RDP should simplify flat/settled portions of baked curve", result.keysSimplified() > 0);
            BoneModel link0Model = skelModel.findBone("link0");
            TimelineModel tl = null;
            for (int i = 0; i < anim.timelineGroups.size; i++) {
                if (anim.timelineGroups.get(i).bone == link0Model && anim.timelineGroups.get(i).timelines.notEmpty()) {
                    tl = anim.timelineGroups.get(i).timelines.first();
                    break;
                }
            }
            assertNotNull("Rotate timeline created", tl);
            assertFalse("Baked timeline contains keys", tl.keys.isEmpty());
        } finally {
            SpringPhysicsManager.clear();
        }
    }
}
