package com.ownProject.rigflow.editor.physics;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.graph.KeyframeSimplifier;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.animation.MixBlend;
import com.ownProject.rigflow.editor.runtime.animation.MixDirection;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintSolver;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraintData;
import com.ownProject.rigflow.editor.undo.UndoManager;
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
                if (tl.timelineGroup != null && com.ownProject.rigflow.editor.app.EditorGlobals.editor != null
                        && skeleton.project != null && skeleton.animationState != null) {
                    tl.timelineGroup.refreshTimeline();
                }
            }
            if (com.ownProject.rigflow.editor.app.EditorGlobals.editor != null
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
        com.ownProject.rigflow.editor.model.TimelineGroupModel group = null;
        for (int i = 0; i < animation.timelineGroups.size; i++) {
            com.ownProject.rigflow.editor.model.TimelineGroupModel g = animation.timelineGroups.get(i);
            if (g.bone == bone) {
                group = g;
                for (int j = 0; j < g.timelines.size; j++) {
                    TimelineModel existing = g.timelines.get(j);
                    if (existing.timelineClass == com.ownProject.rigflow.editor.runtime.animation.RotateTimeline.class) {
                        return existing;
                    }
                }
                break;
            }
        }
        if (group == null) {
            group = new com.ownProject.rigflow.editor.model.TimelineGroupModel();
            group.animation = animation;
            group.bone = bone;
            animation.timelineGroups.add(group);
        }
        TimelineModel tl = new TimelineModel();
        tl.timelineClass = com.ownProject.rigflow.editor.runtime.animation.RotateTimeline.class;
        tl.timelineGroup = group;
        group.timelines.add(tl);
        return tl;
    }

    private static AnimationKey createBakeKey(TimelineModel tl) {
        if (com.ownProject.rigflow.editor.app.EditorGlobals.editor != null
                && com.ownProject.rigflow.editor.app.EditorGlobals.prefs != null) {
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
