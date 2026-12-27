package org.rigflow.editor.physics;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.graph.KeyframeSimplifier;
import org.rigflow.editor.model.AnimationKey;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.TimelineModel;
import org.rigflow.editor.runtime.Bone;
import org.rigflow.editor.runtime.BoneData;
import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.animation.MixBlend;
import org.rigflow.editor.runtime.animation.MixDirection;
import org.rigflow.editor.runtime.animation.SkeletonEvent;
import org.rigflow.editor.runtime.constraint.ConstraintSolver;
import org.rigflow.editor.runtime.constraint.SpringPhysicsConstraint;
import org.rigflow.editor.runtime.constraint.SpringPhysicsConstraintData;
import org.rigflow.editor.undo.UndoManager;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministically simulates {@link SpringPhysicsConfig} chains across an animation frame range
 * on {@code skeleton.previewSkeleton} and bakes the resulting bone rotations into keyframes,
 * optionally simplifying dense curves via {@link KeyframeSimplifier}.
 */
public final class PhysicsBaker {
    public record BakeResult(int bonesBaked, int keysWritten, int keysSimplified) {}

    private PhysicsBaker() {
    }

    public static BakeResult bakeToKeyframes(
            SkeletonModel skeleton,
            AnimationModel animation,
            List<SpringPhysicsConfig> configs,
            float startFrame,
            float endFrame,
            float stepFrames,
            float simplifyTolerance,
            boolean recordUndo) {
        if (skeleton == null || animation == null || configs == null || configs.isEmpty()) {
            return new BakeResult(0, 0, 0);
        }
        float step = Math.max(0.25f, Float.isFinite(stepFrames) ? stepFrames : 1.0f);
        float start = Math.max(0.0f, startFrame);
        float end = Math.max(start, endFrame);
        float fps = (skeleton.project != null && skeleton.project.fps > 0.0f) ? skeleton.project.fps : 30.0f;
        float dt = step / fps;

        Skeleton preview = skeleton.previewSkeleton;
        if (skeleton.skeletonData != null && skeleton.bones != null
                && skeleton.skeletonData.bones.size != skeleton.bones.size) {
            syncHeadlessRuntimeBones(skeleton);
        }
        Array<ConstraintSolver> savedPhysics = new Array<>(preview.physicsConstraints);
        List<SpringPhysicsConstraint> tempSolvers = new ArrayList<>();
        Set<BoneModel> targetBones = new LinkedHashSet<>();
        Array<SkeletonEvent> tempEvents = new Array<>();

        try {
            preview.physicsConstraints.clear();
            for (SpringPhysicsConfig config : configs) {
                if (!config.enabled() || config.boneNames().isEmpty()) {
                    continue;
                }
                SpringPhysicsConstraintData data = config.toConstraintData(skeleton.skeletonData);
                data.windX += SpringPhysicsManager.getGlobalWindX();
                data.windY += SpringPhysicsManager.getGlobalWindY();
                if (data.bones.isEmpty()) {
                    continue;
                }
                SpringPhysicsConstraint solver = new SpringPhysicsConstraint(data, preview);
                if (solver.bones.notEmpty()) {
                    preview.physicsConstraints.add(solver);
                    tempSolvers.add(solver);
                    for (String boneName : config.boneNames()) {
                        BoneModel bm = skeleton.findBone(boneName);
                        if (bm != null) {
                            targetBones.add(bm);
                        }
                    }
                }
            }
            if (tempSolvers.isEmpty() || targetBones.isEmpty()) {
                return new BakeResult(0, 0, 0);
            }

            preview.rebuildUpdateCache();
            preview.setToSetupPose();
            preview.resetPhysics();

            // Pre-warm loop cycles so looping animations settle seamlessly before frame `start`.
            float durationFrames = Math.max(step, end - start);
            int warmupPasses = animation.loopEnabled && durationFrames >= step ? 1 : 0;
            for (int w = 0; w < warmupPasses; w++) {
                for (float f = start; f <= end + 1.0E-4f; f += step) {
                    applyAndStep(animation, preview, f, fps, dt, tempEvents);
                }
            }

            if (recordUndo) {
                UndoManager.beginGroup();
            }

            List<TimelineModel> bakedTimelines = new ArrayList<>(targetBones.size());
            int keysWritten = 0;
            List<BoneModel> orderedBones = new ArrayList<>(targetBones);
            List<Bone> runtimeBones = new ArrayList<>(orderedBones.size());
            for (BoneModel bm : orderedBones) {
                TimelineModel tl = getOrCreateRotateTimeline(animation, bm, recordUndo);
                tl.keys.clear();
                bakedTimelines.add(tl);
                runtimeBones.add(preview.findBone(bm.name));
            }

            for (float f = start; f <= end + 1.0E-4f; f += step) {
                float frame = Math.min(f, end);
                applyAndStep(animation, preview, frame, fps, dt, tempEvents);
                for (int i = 0; i < orderedBones.size(); i++) {
                    Bone rb = runtimeBones.get(i);
                    if (rb == null) {
                        continue;
                    }
                    BoneModel bm = orderedBones.get(i);
                    TimelineModel tl = bakedTimelines.get(i);
                    AnimationKey key = createBakeKey(tl);
                    key.time = frame;
                    key.setAngle(normalizeAngleDeg(rb.arotation - bm.setupRotation));
                    tl.insertKey(key, false);
                    keysWritten++;
                }
                if (frame >= end) {
                    break;
                }
            }

            int keysSimplified = 0;
            if (simplifyTolerance > 0.0f) {
                for (TimelineModel tl : bakedTimelines) {
                    keysSimplified += KeyframeSimplifier.simplifyTimeline(tl, simplifyTolerance, false);
                }
            }
            for (TimelineModel tl : bakedTimelines) {
                if (tl.timelineGroup != null && org.rigflow.editor.app.EditorGlobals.editor != null
                        && skeleton.project != null && skeleton.animationState != null) {
                    tl.timelineGroup.refreshTimeline();
                }
            }
            if (org.rigflow.editor.app.EditorGlobals.editor != null
                    && skeleton.project != null && skeleton.animationState != null) {
                animation.rebuildAnimation();
            }
            if (recordUndo) {
                UndoManager.commitGroup();
            }
            return new BakeResult(orderedBones.size(), keysWritten, keysSimplified);
        } finally {
            preview.physicsConstraints.clear();
            preview.physicsConstraints.addAll(savedPhysics);
            preview.rebuildUpdateCache();
        }
    }

    private static TimelineModel getOrCreateRotateTimeline(AnimationModel animation, BoneModel bone, boolean recordUndo) {
        if (recordUndo) {
            return animation.getRotateTimeline(bone);
        }
        org.rigflow.editor.model.TimelineGroupModel group = null;
        for (int i = 0; i < animation.timelineGroups.size; i++) {
            org.rigflow.editor.model.TimelineGroupModel g = animation.timelineGroups.get(i);
            if (g.bone == bone) {
                group = g;
                for (int j = 0; j < g.timelines.size; j++) {
                    TimelineModel existing = g.timelines.get(j);
                    if (existing.timelineClass == org.rigflow.editor.runtime.animation.RotateTimeline.class) {
                        return existing;
                    }
                }
                break;
            }
        }
        if (group == null) {
            group = new org.rigflow.editor.model.TimelineGroupModel();
            group.animation = animation;
            group.bone = bone;
            animation.timelineGroups.add(group);
        }
        TimelineModel tl = new TimelineModel();
        tl.timelineClass = org.rigflow.editor.runtime.animation.RotateTimeline.class;
        tl.timelineGroup = group;
        group.timelines.add(tl);
        return tl;
    }

    private static AnimationKey createBakeKey(TimelineModel tl) {
        if (org.rigflow.editor.app.EditorGlobals.editor != null
                && org.rigflow.editor.app.EditorGlobals.prefs != null) {
            return new AnimationKey(tl);
        }
        AnimationKey key = new AnimationKey();
        key.timeline = tl;
        key.timelineGroupModel = tl.timelineGroup;
        return key;
    }

    private static void applyAndStep(
            AnimationModel animation,
            Skeleton preview,
            float frame,
            float fps,
            float dt,
            Array<SkeletonEvent> events) {
        events.clear();
        preview.setToSetupPose();
        if (animation.animation != null && animation.animation.timelines.notEmpty()) {
            float timeSec = frame / fps;
            animation.animation.apply(preview, timeSec, timeSec, animation.loopEnabled, events, 1.0f, MixBlend.first, MixDirection.in);
        }
        preview.updateWorldTransform();
        preview.stepPhysics(dt);
        preview.updateWorldTransform();
    }

    private static void syncHeadlessRuntimeBones(SkeletonModel skeleton) {
        if (skeleton == null || skeleton.skeletonData == null || skeleton.previewSkeleton == null) {
            return;
        }
        skeleton.skeletonData.bones.clear();
        skeleton.previewSkeleton.bones.clear();
        java.util.Map<BoneModel, BoneData> dataMap = new java.util.IdentityHashMap<>();
        java.util.Map<BoneModel, Bone> boneMap = new java.util.IdentityHashMap<>();
        for (int i = 0; i < skeleton.bones.size; i++) {
            BoneModel bm = skeleton.bones.get(i);
            if (bm == null) continue;
            BoneData parentData = bm.parent != null ? dataMap.get(bm.parent) : null;
            int idx = skeleton.skeletonData.bones.size;
            bm.index = idx;
            BoneData bd = new BoneData(idx, bm.name != null ? bm.name : ("bone_" + i), parentData);
            bd.x = bm.setupX;
            bd.y = bm.setupY;
            bd.rotation = bm.setupRotation;
            bd.scaleX = bm.setupScaleX == 0.0f ? 1.0f : bm.setupScaleX;
            bd.scaleY = bm.setupScaleY == 0.0f ? 1.0f : bm.setupScaleY;
            bd.length = bm.length;
            skeleton.skeletonData.bones.add(bd);
            dataMap.put(bm, bd);

            Bone parentBone = bm.parent != null ? boneMap.get(bm.parent) : null;
            Bone rb = new Bone(bd, skeleton.previewSkeleton, parentBone);
            rb.setToSetupPose();
            skeleton.previewSkeleton.bones.add(rb);
            boneMap.put(bm, rb);
        }
        skeleton.previewSkeleton.rebuildUpdateCache();
        skeleton.previewSkeleton.updateWorldTransform();
    }

    private static float normalizeAngleDeg(float deg) {
        float out = deg;
        while (out > 180.0f) {
            out -= 360.0f;
        }
        while (out < -180.0f) {
            out += 360.0f;
        }
        return out;
    }
}
