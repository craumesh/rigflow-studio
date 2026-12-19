package com.ownProject.rigflow.editor.properties;

import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.properties.bone.BonePropertyPanel;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Unit and regression tests for Commit 5C: Bone/Slot alignment helpers and consolidated timeline removal.
 */
public class PanelAndTimelineConsolidationTest {
    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= eps);
    }

    private static float angleDiff(float a, float b) {
        return Math.abs((((a - b) % 360.0f) + 540.0f) % 360.0f - 180.0f);
    }

    private static TimelineModel timelineWithKey(TimelineGroupModel group, Class<?> timelineClass, float time) {
        TimelineModel timeline = new TimelineModel();
        timeline.timelineGroup = group;
        timeline.timelineClass = timelineClass;
        AnimationKey key = new AnimationKey(timeline);
        key.time = time;
        timeline.keys.add(key);
        group.timelines.add(timeline);
        return timeline;
    }

    @Test
    public void parseBoneLengthClampsNegativesSupportsRelativeOpsAndRejectsInvalid() {
        assertNear("decimal length", 12.5f, BonePropertyPanel.parseBoneLength("12.5", null), 1.0E-4f);
        assertNear("comma decimal trimmed", 7.25f, BonePropertyPanel.parseBoneLength(" 7,25 ", null), 1.0E-4f);
        assertNear("negative clamps to 0", 0.0f, BonePropertyPanel.parseBoneLength("-15", null), 1.0E-4f);

        assertNear("relative +", 15.0f, BonePropertyPanel.parseBoneLength("+5", 10.0f), 1.0E-4f);
        assertNear("relative +- clamps to 0", 0.0f, BonePropertyPanel.parseBoneLength("+-20", 10.0f), 1.0E-4f);
        assertNear("relative *", 25.0f, BonePropertyPanel.parseBoneLength("*2.5", 10.0f), 1.0E-4f);
        assertNear("relative /", 2.5f, BonePropertyPanel.parseBoneLength("/4", 10.0f), 1.0E-4f);

        assertTrue("null rejected", Float.isNaN(BonePropertyPanel.parseBoneLength(null, 10.0f)));
        assertTrue("empty rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("", 10.0f)));
        assertTrue("whitespace rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("   ", 10.0f)));
        assertTrue("non-numeric rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("abc", 10.0f)));
        assertTrue("NaN rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("NaN", 10.0f)));
        assertTrue("+Infinity rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("Infinity", 10.0f)));
        assertTrue("-Infinity rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("-Infinity", 10.0f)));
        assertTrue("divide by zero rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("/0", 10.0f)));
        assertTrue("multiply without base rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("*2", null)));
        assertTrue("divide without base rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("/2", null)));
        assertTrue("relative NaN operand rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("+NaN", 10.0f)));
        assertTrue("relative Infinity operand rejected", Float.isNaN(BonePropertyPanel.parseBoneLength("*Infinity", 10.0f)));
    }

    private static void updateRuntimeBones(SkeletonModel skeleton) {
        for (BoneModel bone : skeleton.bones) {
            bone.boneData.transformMode = bone.transformMode;
            bone.runtimeBone.active = true;
            bone.runtimeBone.skeletonModel = skeleton;
            bone.runtimeBone.boneModel = bone;
            bone.runtimeBone.setSkeleton(skeleton.runtimeSkeleton);
            bone.runtimeBone.setParent(bone.parent == null ? null : bone.parent.runtimeBone);
            bone.runtimeBone.x = bone.setupX;
            bone.runtimeBone.y = bone.setupY;
            bone.runtimeBone.rotation = bone.setupRotation;
            bone.runtimeBone.scaleX = bone.setupScaleX;
            bone.runtimeBone.scaleY = bone.setupScaleY;
            bone.runtimeBone.shearX = bone.setupShearX;
            bone.runtimeBone.shearY = bone.setupShearY;
            bone.runtimeBone.updateWorldTransform(bone.setupX, bone.setupY, bone.setupRotation,
                bone.setupScaleX, bone.setupScaleY, bone.setupShearX, bone.setupShearY);
        }
    }

    @Test(timeout = 30000)
    public void updateBoneRotationAfterInheritTogglePreservesWorldRotationWithAndWithoutReflection() throws Exception {
        TestFixtures.headless(() -> {
            Project project = new Project();
            SkeletonModel skeleton = project.addSkeleton("bone-inherit");
            BoneModel root = skeleton.bones.notEmpty() ? skeleton.bones.first() : new BoneModel();
            if (skeleton.bones.isEmpty()) {
                root.name = "root";
                root.skeleton = skeleton;
                root.transformMode = TransformMode.normal;
                skeleton.addBone(root);
            }
            root.setupRotation = 30.0f;
            root.setupScaleX = 1.0f;
            root.setupScaleY = 1.0f;

            BoneModel child = new BoneModel();
            child.name = "child";
            child.skeleton = skeleton;
            child.parent = root;
            child.transformMode = TransformMode.normal;
            child.setupScaleX = 1.0f;
            child.setupScaleY = 1.0f;
            child.setupRotation = 45.0f;
            skeleton.addBone(child);
            updateRuntimeBones(skeleton);

            float initialWorld = child.getWorldRotationX();
            assertNear("initial unreflected world rotation", 75.0f, initialWorld, 1.0E-3f);

            child.transformMode = TransformMode.noRotationOrReflection;
            BonePropertyPanel.updateBoneRotationAfterInheritToggle(child);
            assertNear("disabling inherit stores world rotation", 75.0f, child.setupRotation, 1.0E-3f);
            updateRuntimeBones(skeleton);
            assertTrue("world rotation preserved when disabling inherit",
                angleDiff(initialWorld, child.getWorldRotationX()) <= 1.0E-3f);

            child.transformMode = TransformMode.normal;
            BonePropertyPanel.updateBoneRotationAfterInheritToggle(child);
            assertNear("re-enabling inherit recovers local rotation", 45.0f, child.setupRotation, 1.0E-3f);
            updateRuntimeBones(skeleton);
            assertTrue("world rotation preserved when re-enabling inherit",
                angleDiff(initialWorld, child.getWorldRotationX()) <= 1.0E-3f);

            // Reflected parent (negative X scale): toggling inherit rotation back ON must flip via 360 - local.
            root.setupScaleX = -1.0f;
            child.transformMode = TransformMode.normal;
            child.setupRotation = 45.0f;
            updateRuntimeBones(skeleton);
            float reflectedWorld = child.getWorldRotationX();
            assertTrue("reflection sign is negative", child.getReflectionSign() < 0.0f);

            child.transformMode = TransformMode.noRotationOrReflection;
            BonePropertyPanel.updateBoneRotationAfterInheritToggle(child);
            updateRuntimeBones(skeleton);
            assertTrue("world rotation preserved when disabling inherit under reflected parent",
                angleDiff(reflectedWorld, child.getWorldRotationX()) <= 1.0E-3f);

            child.transformMode = TransformMode.normal;
            BonePropertyPanel.updateBoneRotationAfterInheritToggle(child);
            assertNear("reflected inherit-on recovers original local rotation via 360 - local",
                45.0f, ((child.setupRotation % 360.0f) + 360.0f) % 360.0f, 1.0E-3f);
            updateRuntimeBones(skeleton);
            assertTrue("reflected world rotation preserved after inherit toggle",
                angleDiff(reflectedWorld, child.getWorldRotationX()) <= 1.0E-3f);
            return null;
        });
    }

    @Test(timeout = 30000)
    public void removeTimelinesMatchingAndDelegatedCallersRemoveAndPruneCleanly() throws Exception {
        TestFixtures.headless(() -> {
            Project project = new Project();
            SkeletonModel skeleton = project.addSkeleton("timeline-consolidation");

            BoneModel bone = new BoneModel();
            bone.name = "bone";
            bone.skeleton = skeleton;
            bone.transformMode = TransformMode.normal;
            skeleton.addBone(bone);

            SlotModel slot = new SlotModel();
            slot.name = "slot";
            slot.skeleton = skeleton;
            slot.bone = bone;
            skeleton.slots.add(slot);

            MeshAttachmentModel mesh = new MeshAttachmentModel();
            mesh.name = "mesh";
            mesh.slot = slot;

            IkConstraintModel ik = new IkConstraintModel();
            ik.name = "ik";
            skeleton.ikConstraints.add(ik);

            TransformConstraintModel tc = new TransformConstraintModel();
            tc.name = "tc";
            skeleton.transformConstraints.add(tc);

            PathConstraintModel pc = new PathConstraintModel();
            pc.name = "pc";
            skeleton.pathConstraints.add(pc);

            EventModel event = new EventModel();
            event.name = "hit";
            event.skeleton = skeleton;
            event.folder = skeleton.eventsRoot;
            skeleton.eventsRoot.addItem(event, false);
            skeleton.events.add(event);

            AnimationModel anim = new AnimationModel();
            anim.name = "anim";
            anim.skeleton = skeleton;
            skeleton.animations.add(anim);

            TimelineGroupModel boneGroup = new TimelineGroupModel();
            boneGroup.animation = anim;
            boneGroup.bone = bone;
            anim.timelineGroups.add(boneGroup);

            TimelineModel ikTl = timelineWithKey(boneGroup, IkConstraintTimeline.class, 0.25f);
            ikTl.ikConstraint = ik;
            TimelineModel tcTl = timelineWithKey(boneGroup, TransformConstraintTimeline.class, 0.5f);
            tcTl.transformConstraint = tc;
            TimelineModel pcTl = timelineWithKey(boneGroup, PathConstraintPositionTimeline.class, 0.75f);
            pcTl.pathConstraint = pc;
            TimelineModel deformTl = timelineWithKey(boneGroup, DeformTimeline.class, 1.0f);
            deformTl.targetAttachment = mesh;
            deformTl.slot = slot;
            TimelineModel rotateTl = timelineWithKey(boneGroup, RotateTimeline.class, 1.25f);

            TimelineGroupModel eventGroup = new TimelineGroupModel();
            eventGroup.animation = anim;
            anim.timelineGroups.add(eventGroup);
            TimelineModel eventTl = timelineWithKey(eventGroup, EventTimeline.class, 0.5f);
            eventTl.event = event;

            assertFalse("non-matching predicate returns false", skeleton.removeTimelinesMatching(t -> false, true));
            assertEquals("both groups present before removals", 2, anim.timelineGroups.size);

            skeleton.removeIkConstraintTimelines(ik);
            assertFalse("IK timeline removed", boneGroup.timelines.contains(ikTl, true));

            skeleton.removeTransformConstraintTimelines(tc);
            assertFalse("Transform constraint timeline removed", boneGroup.timelines.contains(tcTl, true));

            skeleton.removePathConstraintTimelines(pc);
            assertFalse("Path constraint timeline removed", boneGroup.timelines.contains(pcTl, true));

            mesh.removeDeformKeys();
            assertFalse("Deform timeline removed", boneGroup.timelines.contains(deformTl, true));

            assertTrue("unrelated RotateTimeline remains in boneGroup", boneGroup.timelines.contains(rotateTl, true));
            assertEquals("boneGroup retains 1 remaining timeline", 1, boneGroup.timelines.size);
            assertEquals("refreshed boneGroup summary keeps RotateTimeline key", 1, boneGroup.summaryKeys.size);

            event.delete();
            assertFalse("Event timeline group pruned when emptied", anim.timelineGroups.contains(eventGroup, true));
            assertFalse("Event removed from skeleton", skeleton.events.contains(event, true));
            assertEquals("only non-empty boneGroup remains", 1, anim.timelineGroups.size);

            assertTrue("matching predicate removes final RotateTimeline and returns true",
                skeleton.removeTimelinesMatching(t -> t.timelineClass == RotateTimeline.class, true));
            assertEquals("empty boneGroup pruned after last timeline removed", 0, anim.timelineGroups.size);
            return null;
        });
    }
}
