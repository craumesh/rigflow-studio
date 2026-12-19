package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.test.ExportScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Unit tests for model decomposition: decomposition of {@link SkeletonModel} and {@link AnimationKeyStateManager}
 * into focused collaborators ({@link ConstraintOrderSolver}, {@link SkeletonNormalizer},
 * {@link SkeletonRuntimeSynchronizer}, {@link SkeletonDeletionService}, {@link BezierCurveSplitter},
 * {@link KeyStateEvaluator}, {@link AnimationKeyWriter}, {@link AutoKeyCoordinator}).
 */
public class ModelDecompositionTest {
    @Test(timeout = 120000)
    public void constraintOrderSolverComputesTopologicalOrderAndInsertsConstraints() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            skeleton.updateWorldTransform();

            Array<ConstraintModel> computed = new Array<>();
            ConstraintOrderSolver.computeConstraintOrder(skeleton, computed);
            assertEquals("all 3 fixture constraints ordered", 3, computed.size);
            IkConstraintModel armIk = skeleton.findIkConstraint("arm-ik");
            TransformConstraintModel follow = skeleton.findTransformConstraint("follow");
            PathConstraintModel tailPath = skeleton.findPathConstraint("tail-path");
            assertNotNull("arm-ik present", armIk);
            assertNotNull("follow present", follow);
            assertNotNull("tail-path present", tailPath);
            // follow targets arm_upper which is constrained by arm-ik, so arm-ik must precede follow.
            assertTrue("arm-ik ordered before dependent follow constraint",
                    computed.indexOf(armIk, true) < computed.indexOf(follow, true));

            // Facade delegation matches ConstraintOrderSolver directly.
            Array<ConstraintModel> viaSkeleton = new Array<>();
            skeleton.computeConstraintOrder(viaSkeleton);
            assertEquals("SkeletonModel.computeConstraintOrder matches solver", computed, viaSkeleton);

            // getActiveConstraintIndex skips inactive constraints and rejects missing constraints.
            follow.active = false;
            int tailActiveIndex = ConstraintOrderSolver.getActiveConstraintIndex(skeleton, tailPath);
            assertEquals("active index skips inactive constraint",
                    skeleton.constraints.indexOf(armIk, true) < skeleton.constraints.indexOf(tailPath, true) ? 1 : 0,
                    tailActiveIndex);
            assertEquals("SkeletonModel.getActiveConstraintIndex delegates",
                    tailActiveIndex, skeleton.getActiveConstraintIndex(tailPath));
            follow.active = true;

            TransformConstraintModel missing = new TransformConstraintModel();
            missing.skeleton = skeleton;
            missing.name = "missing-tc";
            boolean threw = false;
            try {
                ConstraintOrderSolver.getActiveConstraintIndex(skeleton, missing);
            } catch (RuntimeException expected) {
                threw = true;
            }
            assertTrue("missing constraint throws RuntimeException", threw);

            // Test inserting a constraint both after an existing dependency and at the front of order.
            BoneModel hip = skeleton.findBone("hip");
            BoneModel spine = skeleton.findBone("spine");
            assertNotNull("hip exists", hip);
            assertNotNull("spine exists", spine);

            TransformConstraintModel dependent = new TransformConstraintModel();
            dependent.skeleton = skeleton;
            dependent.name = "dependent-on-follow";
            dependent.targetBone = skeleton.findBone("follower");
            dependent.bones.add(spine);
            skeleton.transformConstraints.add(dependent);
            ConstraintOrderSolver.insertConstraint(skeleton, dependent);

            int followIdx = skeleton.constraints.indexOf(follow, true);
            int depIdx = skeleton.constraints.indexOf(dependent, true);
            assertEquals("dependent constraint inserted immediately after follow", followIdx + 1, depIdx);

            // Test front insertion when constraint is first in topological order.
            IkConstraintModel firstConstraint = new IkConstraintModel();
            firstConstraint.skeleton = skeleton;
            firstConstraint.name = "root-first-ik";
            firstConstraint.bones.add(hip);
            skeleton.ikConstraints.insert(0, firstConstraint);
            skeleton.pathConstraints.clear();
            skeleton.transformConstraints.clear();
            skeleton.constraints.clear();
            skeleton.constraints.add(armIk);
            skeleton.ikConstraints.clear();
            skeleton.ikConstraints.addAll(firstConstraint, armIk);
            skeleton.insertConstraint(firstConstraint);
            assertSame("first-in-order constraint inserted at index 0", firstConstraint, skeleton.constraints.first());
            return null;
        });
    }

    @Test(timeout = 120000)
    public void skeletonNormalizerRepairsLoadedAnomaliesAndValidates() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            SkeletonModel otherSkeleton = new SkeletonModel();
            otherSkeleton.project = project;

            Editor editor = EditorGlobals.editor;
            Project previousProject = editor.project;
            editor.project = project;
            ModelUiPort previousPort = ModelUiBridge.setPort(ModelUiPort.NOOP);
            EditorUi previousUi = EditorGlobals.ui;
            EditorGlobals.ui = null;
            try {
                // 1. Add invalid skin selection, wrong-skeleton bone, too-few-vertex mesh, wrong-skeleton clipping endSlot, duplicate slot name.
                SkinModel foreignSkin = new SkinModel();
                foreignSkin.skeleton = otherSkeleton;
                foreignSkin.name = "foreign";
                skeleton.skin = foreignSkin;

                BoneModel badBone = new BoneModel();
                badBone.skeleton = otherSkeleton;
                badBone.name = "bad-bone";
                skeleton.bones.add(badBone);

                SlotModel armSlot = skeleton.findSlot("arm_slot");
                assertNotNull("arm_slot exists", armSlot);
                MeshAttachmentModel badMesh = new MeshAttachmentModel();
                badMesh.slot = armSlot;
                badMesh.name = "too-few-verts";
                badMesh.weights = new WeightVertex(badMesh);
                badMesh.vertices.addAll(0f, 0f, 1f, 1f);
                skeleton.attachments.add(badMesh);

                SlotModel glowSlot = skeleton.findSlot("glow_slot");
                assertNotNull("glow_slot exists", glowSlot);
                SlotModel foreignEndSlot = new SlotModel();
                foreignEndSlot.skeleton = otherSkeleton;
                foreignEndSlot.name = "glow_slot";
                ClippingAttachmentModel clip = new ClippingAttachmentModel();
                clip.slot = armSlot;
                clip.name = "repair-clip";
                clip.endSlot = foreignEndSlot;
                clip.weights = new WeightVertex(clip);
                clip.vertices.addAll(0f, 0f, 10f, 0f, 10f, 10f);
                skeleton.attachments.add(clip);

                SlotModel bodySlot = skeleton.findSlot("body_slot");
                assertNotNull("body_slot exists", bodySlot);
                bodySlot.name = armSlot.name;

                SkeletonNormalizer.normalizeLoaded(skeleton);

                assertNull("invalid active skin cleared", skeleton.skin);
                assertFalse("wrong-skeleton bone removed", skeleton.bones.contains(badBone, true));
                assertFalse("too-few-vertices attachment removed", skeleton.attachments.contains(badMesh, true));
                assertSame("clipping endSlot repaired to matching skeleton slot", glowSlot, clip.endSlot);
                assertTrue("duplicate slot name disambiguated cleanly", !bodySlot.name.equals(armSlot.name));

                // 2. Test validateLoaded: recomputes empty constraint order and prunes deleted skins from bone/constraint lists.
                SkinModel deletedSkin = new SkinModel();
                deletedSkin.skeleton = skeleton;
                deletedSkin.name = "deleted-skin";
                BoneModel hip = skeleton.findBone("hip");
                hip.skins.add(deletedSkin);
                ConstraintModel constraint = skeleton.constraints.first();
                constraint.skins.add(deletedSkin);
                skeleton.constraints.clear();

                skeleton.validateLoaded();

                assertTrue("constraints repopulated on validateLoaded", skeleton.constraints.notEmpty());
                assertFalse("deleted skin removed from bone", hip.skins.contains(deletedSkin, true));
                assertFalse("deleted skin removed from constraint", constraint.skins.contains(deletedSkin, true));
            } finally {
                EditorGlobals.ui = previousUi;
                ModelUiBridge.setPort(previousPort);
                editor.project = previousProject;
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void skeletonRuntimeSynchronizerHandlesSetupPoseBoneSortAndRuntimeSync() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);

            BoneModel hip = skeleton.findBone("hip");
            BoneModel armUpper = skeleton.findBone("arm_upper");
            BoneModel armLower = skeleton.findBone("arm_lower");
            IkConstraintModel armIk = skeleton.findIkConstraint("arm-ik");
            SlotModel bodySlot = skeleton.findSlot("body_slot");
            assertNotNull("hip exists", hip);
            assertNotNull("arm_upper exists", armUpper);
            assertNotNull("arm_lower exists", armLower);
            assertNotNull("arm-ik exists", armIk);
            assertNotNull("body_slot exists", bodySlot);

            // Mutate animated state away from setup pose and verify setToSetupPose resets everything.
            hip.animateX = hip.setupX + 25f;
            hip.animateRotation = hip.setupRotation + 45f;
            armIk.animateMix = 0.1f;
            skeleton.drawOrder.swap(0, 1);

            SkeletonRuntimeSynchronizer.setToSetupPose(skeleton);

            assertNear("hip animateX reset to setupX", hip.setupX, hip.animateX, 1e-4f);
            assertNear("hip animateRotation reset to setupRotation", hip.setupRotation, hip.animateRotation, 1e-4f);
            assertNear("arm-ik animateMix reset to setupMix", armIk.setupMix, armIk.animateMix, 1e-4f);
            assertEquals("drawOrder reset to slots", skeleton.slots, skeleton.drawOrder);

            // Deliberately invert arm_lower before arm_upper and sort parent-first.
            int upperIndex = skeleton.bones.indexOf(armUpper, true);
            int lowerIndex = skeleton.bones.indexOf(armLower, true);
            skeleton.bones.swap(upperIndex, lowerIndex);
            assertTrue("arm_lower temporarily precedes parent arm_upper",
                    skeleton.bones.indexOf(armLower, true) < skeleton.bones.indexOf(armUpper, true));

            SkeletonRuntimeSynchronizer.sortBones(skeleton);
            for (int i = 0; i < skeleton.bones.size; ++i) {
                BoneModel bone = skeleton.bones.get(i);
                assertEquals("bone.index synchronized with sorted position", i, bone.index);
                if (bone.parent != null) {
                    assertTrue("parent precedes child for " + bone.name, bone.parent.index < bone.index);
                }
            }

            // Build runtime skeleton, mutate runtime state, and verify syncFromRuntime copies back to model.
            ModelUiPort previousPort = ModelUiBridge.setPort(ModelUiPort.NOOP);
            try {
                SkeletonRuntimeSynchronizer.updateWorldTransform(skeleton);
                hip.runtimeBone.x = 77.5f;
                hip.runtimeBone.rotation = 33.25f;
                bodySlot.runtimeSlot.color.set(0.25f, 0.5f, 0.75f, 0.9f);

                SkeletonRuntimeSynchronizer.syncFromRuntime(skeleton);

                assertNear("hip animateX synced from runtimeBone", 77.5f, hip.animateX, 1e-4f);
                assertNear("hip animateRotation synced from runtimeBone", 33.25f, hip.animateRotation, 1e-4f);
                assertNear("body_slot animateColor.r synced", 0.25f, bodySlot.animateColor.r, 1e-4f);
                assertNear("body_slot animateColor.a synced", 0.9f, bodySlot.animateColor.a, 1e-4f);
            } finally {
                ModelUiBridge.setPort(previousPort);
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void skeletonDeletionServiceHandlesDeleteAndReplaceAttachment() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            Editor editor = EditorGlobals.editor;
            Project previousProject = editor.project;
            editor.project = project;
            ModelUiPort previousPort = ModelUiBridge.setPort(ModelUiPort.NOOP);
            EditorUi previousUi = EditorGlobals.ui;
            EditorGlobals.ui = null;
            try {
                skeleton.updateWorldTransform();

                SlotModel armSlot = skeleton.findSlot("arm_slot");
                assertNotNull("arm_slot exists", armSlot);
                AttachmentModel armAttachment = skeleton.findAttachmentModel(armSlot, "arm");
                assertNotNull("arm attachment exists", armAttachment);
                assertTrue("arm attachment is RegionAttachmentModel", armAttachment instanceof RegionAttachmentModel);

                armSlot.activeAttachment = armAttachment;
                armSlot.animateAttachment = armAttachment;

                // Count animation keys referencing armAttachment before replacement.
                int keyedRefsBefore = countAttachmentKeyRefs(skeleton, armAttachment);
                assertTrue("walk animation keys arm attachment", keyedRefsBefore > 0);

                RegionAttachmentModel replacement = new RegionAttachmentModel((RegionAttachmentModel)armAttachment, skeleton);
                replacement.name = "arm_replaced";
                SkeletonDeletionService.replaceAttachment(skeleton, armAttachment, replacement);

                assertFalse("old attachment replaced in skeleton list", skeleton.attachments.contains(armAttachment, true));
                assertTrue("replacement added to skeleton list", skeleton.attachments.contains(replacement, true));
                assertSame("slot activeAttachment updated", replacement, armSlot.activeAttachment);
                assertSame("slot animateAttachment updated", replacement, armSlot.animateAttachment);
                assertEquals("old attachment keys reassigned to replacement", 0, countAttachmentKeyRefs(skeleton, armAttachment));
                assertEquals("all attachment keys point to replacement", keyedRefsBefore, countAttachmentKeyRefs(skeleton, replacement));

                // Deleting replacement clears list, slot references, and animation keys.
                SkeletonDeletionService.deleteAttachment(skeleton, replacement, true, false);
                assertFalse("deleted replacement removed from skeleton", skeleton.attachments.contains(replacement, true));
                assertNull("slot activeAttachment cleared", armSlot.activeAttachment);
                assertNull("slot animateAttachment cleared", armSlot.animateAttachment);
                assertEquals("attachment timeline keys removed", 0, countAttachmentKeyRefs(skeleton, replacement));

                // Verify constraint, slot, and recursive bone deletions execute cleanly through service.
                TransformConstraintModel follow = skeleton.findTransformConstraint("follow");
                assertNotNull("follow exists", follow);
                SkeletonDeletionService.deleteTransformConstraint(skeleton, follow);
                assertFalse("follow removed from transformConstraints", skeleton.transformConstraints.contains(follow, true));

                BoneModel tail1 = skeleton.findBone("tail1");
                assertNotNull("tail1 exists", tail1);
                int deletedBones = SkeletonDeletionService.deleteBone(skeleton, tail1, 0);
                assertEquals("tail1 and tail2 deleted recursively", 2, deletedBones);
                assertFalse("tail1 removed", skeleton.bones.contains(tail1, true));
            } finally {
                EditorGlobals.ui = previousUi;
                ModelUiBridge.setPort(previousPort);
                editor.project = previousProject;
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void bezierCurveSplitterPreservesDeCasteljauGeometryAndEdgeCases() throws Exception {
        TestFixtures.headless(() -> {
            TimelineModel timeline = new TimelineModel();
            AnimationKey k0 = new AnimationKey(timeline);
            k0.time = 0f;
            k0.curveType = CurveType.curve;
            float cx1 = 0.25f;
            float cy1 = 0.1f;
            float cx2 = 0.75f;
            float cy2 = 0.9f;
            k0.cx1 = cx1;
            k0.cy1 = cy1;
            k0.cx2 = cx2;
            k0.cy2 = cy2;

            AnimationKey k2 = new AnimationKey(timeline);
            k2.time = 20f;
            k2.curveType = CurveType.linear;
            timeline.keys.addAll(k0, k2);

            AnimationKey mid = new AnimationKey(timeline);
            mid.time = 10f;
            float t = (mid.time - k0.time) / (k2.time - k0.time);

            BezierCurveSplitter.splitNeighborCurve(timeline, mid);

            assertEquals("inserted mid key uses Bezier curve", CurveType.curve, mid.curveType);

            float[] splitPt = evalCubicBezier(cx1, cy1, cx2, cy2, t);
            for (float s : new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}) {
                float[] leftOrig = evalCubicBezier(cx1, cy1, cx2, cy2, t * s);
                float[] leftSplit = evalCubicBezier(k0.cx1, k0.cy1, k0.cx2, k0.cy2, s);
                assertNear("left segment x preserves De Casteljau at s=" + s, leftOrig[0], leftSplit[0] * splitPt[0], 1e-4f);
                assertNear("left segment y preserves De Casteljau at s=" + s, leftOrig[1], leftSplit[1] * splitPt[1], 1e-4f);

                float[] rightOrig = evalCubicBezier(cx1, cy1, cx2, cy2, t + s * (1f - t));
                float[] rightSplit = evalCubicBezier(mid.cx1, mid.cy1, mid.cx2, mid.cy2, s);
                assertNear("right segment x preserves De Casteljau at s=" + s,
                        rightOrig[0], splitPt[0] + rightSplit[0] * (1f - splitPt[0]), 1e-4f);
                assertNear("right segment y preserves De Casteljau at s=" + s,
                        rightOrig[1], splitPt[1] + rightSplit[1] * (1f - splitPt[1]), 1e-4f);
            }

            // Degenerate zero-denominator splitCurveEnd falls back to standard cubic handles instead of NaN/Inf.
            AnimationKey edgeKey = new AnimationKey(timeline);
            BezierCurveSplitter.splitCurveEnd(edgeKey, 1f, 1f, 1f, 1f, 1f);
            assertNear("degenerate splitCurveEnd cx1 fallback", 0.25f, edgeKey.cx1, 1e-5f);
            assertNear("degenerate splitCurveEnd cy1 fallback", 0f, edgeKey.cy1, 1e-5f);
            assertNear("degenerate splitCurveEnd cx2 fallback", 0.75f, edgeKey.cx2, 1e-5f);
            assertNear("degenerate splitCurveEnd cy2 fallback", 1f, edgeKey.cy2, 1e-5f);

            // Stepped neighbor propagation and trailing linear default.
            TimelineModel steppedTimeline = new TimelineModel();
            AnimationKey s0 = new AnimationKey(steppedTimeline);
            s0.time = 0f;
            s0.curveType = CurveType.stepped;
            AnimationKey s2 = new AnimationKey(steppedTimeline);
            s2.time = 10f;
            steppedTimeline.keys.addAll(s0, s2);

            AnimationKey sMid = new AnimationKey(steppedTimeline);
            sMid.time = 5f;
            BezierCurveSplitter.splitNeighborCurve(steppedTimeline, sMid);
            assertEquals("mid key inherits stepped curve from preceding key", CurveType.stepped, sMid.curveType);

            AnimationKey trailing = new AnimationKey(steppedTimeline);
            trailing.time = 20f;
            BezierCurveSplitter.splitNeighborCurve(steppedTimeline, trailing);
            assertEquals("trailing key after last keeps default linear curve", CurveType.linear, trailing.curveType);
            return null;
        });
    }

    @Test(timeout = 120000)
    public void keyStateEvaluatorDetectsUnchangedKeyedAndModifiedStatesHeadlessly() throws Exception {
        TestFixtures.headless(() -> {
            Project project = ExportScenes.fixture();
            SkeletonModel skeleton = TestFixtures.skeleton(project);
            skeleton.updateWorldTransform();

            AnimationModel walk = null;
            for (AnimationModel anim : skeleton.animations) {
                if ("walk".equals(anim.name)) {
                    walk = anim;
                    break;
                }
            }
            assertNotNull("walk animation exists", walk);
            walk.selected = true;
            skeleton.visible = true;

            BoneModel hip = skeleton.findBone("hip");
            SlotModel armSlot = skeleton.findSlot("arm_slot");
            SlotModel glowSlot = skeleton.findSlot("glow_slot");
            SlotModel meshSlot = skeleton.findSlot("mesh_slot");
            VertexAttachmentModel badge = (VertexAttachmentModel)skeleton.findAttachmentModel(armSlot, "badge");
            assertNotNull("hip exists", hip);
            assertNotNull("arm_slot exists", armSlot);
            assertNotNull("glow_slot exists", glowSlot);
            assertNotNull("mesh_slot exists", meshSlot);
            assertNotNull("badge deform attachment exists", badge);

            boolean prevAnimateMode = EditorGlobals.editor.animateMode;
            ModelUiPort previousPort = ModelUiBridge.setPort(ModelUiPort.NOOP);
            EditorGlobals.editor.animateMode = true;
            try {
                // Frame 0 on hip RotateTimeline has angle=0 -> matches setupRotation -> KEYED.
                hip.animateRotation = hip.setupRotation;
                assertEquals("hip rotation at keyed frame 0 matches setup -> STATE_KEYED",
                        AnimationKeyStateManager.STATE_KEYED,
                        KeyStateEvaluator.getBoneState(hip, RotateTimeline.class, 0f));

                // Frame 6 is halfway between frame 0 (0 deg) and frame 12 (15 deg) with linear curve -> angle = 7.5.
                hip.animateRotation = hip.setupRotation + 7.5f;
                assertEquals("hip rotation matching interpolated value at unkeyed frame 6 -> STATE_UNCHANGED",
                        AnimationKeyStateManager.STATE_UNCHANGED,
                        KeyStateEvaluator.getBoneState(hip, RotateTimeline.class, 6f));

                // Perturbing animateRotation -> STATE_MODIFIED.
                hip.animateRotation = hip.setupRotation + 22.0f;
                assertEquals("perturbed hip rotation -> STATE_MODIFIED",
                        AnimationKeyStateManager.STATE_MODIFIED,
                        KeyStateEvaluator.getBoneState(hip, RotateTimeline.class, 6f));

                // Headless overload for TwoColorTimeline on glow_slot at frame 0 (light=ffffffff, dark=000000).
                glowSlot.animateColor.set(1f, 1f, 1f, 1f);
                glowSlot.animatedDarkColor.set(0f, 0f, 0f, 1f);
                assertEquals("glow_slot at frame 0 matching key -> STATE_KEYED",
                        AnimationKeyStateManager.STATE_KEYED,
                        KeyStateEvaluator.getSlotColorState(glowSlot, walk, 0f));

                glowSlot.animateColor.set(0.2f, 0.3f, 0.4f, 1f);
                assertEquals("glow_slot color perturbed -> STATE_MODIFIED",
                        AnimationKeyStateManager.STATE_MODIFIED,
                        KeyStateEvaluator.getSlotColorState(glowSlot, walk, 0f));

                // Headless overload for slot attachment state at frame 0 (arm_slot keyed to "arm").
                AttachmentModel arm = skeleton.findAttachmentModel(armSlot, "arm");
                armSlot.animateAttachment = arm;
                assertEquals("arm_slot matching frame 0 attachment -> STATE_KEYED",
                        AnimationKeyStateManager.STATE_KEYED,
                        KeyStateEvaluator.getSlotAttachmentState(armSlot, 0f));

                armSlot.animateAttachment = badge;
                assertEquals("arm_slot attachment modified at frame 0 -> STATE_MODIFIED",
                        AnimationKeyStateManager.STATE_MODIFIED,
                        KeyStateEvaluator.getSlotAttachmentState(armSlot, 0f));

                // Headless overload for draw order state at frame 0 (unmodified setup order vs swapped).
                skeleton.drawOrder.clear();
                skeleton.drawOrder.addAll(skeleton.slots);
                assertEquals("drawOrder matching setup order at frame 0 -> STATE_UNCHANGED",
                        AnimationKeyStateManager.STATE_UNCHANGED,
                        KeyStateEvaluator.getDrawOrderState(skeleton, 0f));
                skeleton.drawOrder.swap(0, 1);
                assertEquals("swapped drawOrder -> STATE_MODIFIED",
                        AnimationKeyStateManager.STATE_MODIFIED,
                        KeyStateEvaluator.getDrawOrderState(skeleton, 0f));

                // Deform evaluation via KeyStateEvaluator at frame 12 (walk deform key on badge: [1, 2, -1, ...]).
                FloatArray deform = KeyStateEvaluator.computeDeformedVertices(badge, walk, 12f);
                assertTrue("deform vertices computed non-empty at frame 12", deform.size >= 8);
                assertNear("first deform x at frame 12 matches key", 1.0f, deform.get(0), 1e-4f);
                assertNear("first deform y at frame 12 matches key", 2.0f, deform.get(1), 1e-4f);

                // Deform state when setup differs from frame 12 deform key.
                armSlot.animateAttachment = badge;
                skeleton.updateWorldTransform();
                assertEquals("badge deform differs from setup at frame 12 -> STATE_MODIFIED",
                        AnimationKeyStateManager.STATE_MODIFIED,
                        KeyStateEvaluator.getDeformState(badge, 12f));
            } finally {
                EditorGlobals.editor.animateMode = prevAnimateMode;
                ModelUiBridge.setPort(previousPort);
            }
            return null;
        });
    }

    private static int countAttachmentKeyRefs(SkeletonModel skeleton, AttachmentModel attachment) {
        int count = 0;
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                for (TimelineModel timeline : group.timelines) {
                    if (timeline.targetAttachment == attachment) {
                        ++count;
                    }
                    for (AnimationKey key : timeline.keys) {
                        if (key.attachmentModel == attachment) {
                            ++count;
                        }
                    }
                }
            }
        }
        return count;
    }

    private static float[] evalCubicBezier(float cx1, float cy1, float cx2, float cy2, float t) {
        float inv = 1f - t;
        float t2 = t * t;
        float inv2 = inv * inv;
        float x = 3f * inv2 * t * cx1 + 3f * inv * t2 * cx2 + t2 * t;
        float y = 3f * inv2 * t * cy1 + 3f * inv * t2 * cy2 + t2 * t;
        return new float[]{x, y};
    }

    private static void assertNear(String message, float expected, float actual, float tolerance) {
        assertTrue(message + ": expected <" + expected + "> +- " + tolerance + " but was <" + actual + ">",
                Math.abs(expected - actual) <= tolerance);
    }
}
