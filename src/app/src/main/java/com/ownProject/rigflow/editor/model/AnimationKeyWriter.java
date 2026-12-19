package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

/**
 * Writes keyframes into animation timelines for bones, slots, attachments, constraints, draw order, and events.
 */
public final class AnimationKeyWriter {
    private AnimationKeyWriter() {
    }

    public static void keyBoneScale(BoneModel boneModel) {
        if (!boneModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = boneModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getScaleTimeline(boneModel);
        AnimationKey key = new AnimationKey(timeline);
        if (boneModel.isFullyConstrained(true, false, false, false, false)) {
            EditorBone editorBone = boneModel.runtimeBone;
            if (!editorBone.appliedValid) {
                editorBone.updateAppliedTransform();
            }
            boneModel.animateScaleX = editorBone.ascaleX;
            boneModel.animateScaleY = editorBone.ascaleY;
        }
        key.setValueX(boneModel.animateScaleX / boneModel.setupScaleX);
        key.setValueY(boneModel.animateScaleY / boneModel.setupScaleY);
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        animation.rebuildAnimation();
    }

    public static void keyBoneTranslate(BoneModel boneModel) {
        if (!boneModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = boneModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getTranslateTimeline(boneModel);
        AnimationKey key = new AnimationKey(timeline);
        if (boneModel.isFullyConstrained(false, false, true, false, false)) {
            EditorBone editorBone = boneModel.runtimeBone;
            if (!editorBone.appliedValid) {
                editorBone.updateAppliedTransform();
            }
            boneModel.animateX = editorBone.ax;
            boneModel.animateY = editorBone.ay;
        }
        key.setValueX(boneModel.animateX - boneModel.setupX);
        key.setValueY(boneModel.animateY - boneModel.setupY);
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        animation.rebuildAnimation();
    }

    public static void keyBoneRotate(BoneModel boneModel) {
        if (!boneModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = boneModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getRotateTimeline(boneModel);
        AnimationKey key = new AnimationKey(timeline);
        if (boneModel.isFullyConstrained(false, true, false, false, false)) {
            EditorBone editorBone = boneModel.runtimeBone;
            if (!editorBone.appliedValid) {
                editorBone.updateAppliedTransform();
            }
            boneModel.animateRotation = editorBone.arotation;
        }
        key.setAngle(EditorGlobals.normalizeAngle(boneModel.animateRotation - boneModel.setupRotation));
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        animation.rebuildAnimation();
    }

    public static void keyBoneShear(BoneModel boneModel) {
        if (!boneModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = boneModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getShearTimeline(boneModel);
        AnimationKey key = new AnimationKey(timeline);
        if (boneModel.isFullyConstrained(false, false, false, false, true)) {
            EditorBone editorBone = boneModel.runtimeBone;
            if (!editorBone.appliedValid) {
                editorBone.updateAppliedTransform();
            }
            key.setValueX(editorBone.ashearX - boneModel.setupShearX);
            key.setValueY(editorBone.ashearY - boneModel.setupShearY);
        } else {
            key.setValueX(boneModel.animateShearX - boneModel.setupShearX);
            key.setValueY(boneModel.animateShearY - boneModel.setupShearY);
        }
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        animation.rebuildAnimation();
    }

    public static void keyDeform(VertexAttachmentModel vertexAttachmentModel) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = vertexAttachmentModel.getActiveSkeleton().getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        VertexAttachmentModel deformTarget = vertexAttachmentModel;
        if (vertexAttachmentModel instanceof MeshAttachmentModel) {
            MeshAttachmentModel meshAttachment = (MeshAttachmentModel)vertexAttachmentModel;
            if (meshAttachment.inheritDeform) {
                deformTarget = meshAttachment.parentMesh;
            }
        }
        TimelineModel timeline = animation.getDeformTimeline(vertexAttachmentModel.slot.bone, vertexAttachmentModel.slot, deformTarget);
        AnimationKey animationKey = new AnimationKey(timeline);
        animationKey.deformOffsets = new SparseFloatArray(deformTarget.weights.floatItems);
        animationKey.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(animationKey.time);
        if (existingKey != null) {
            animationKey.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, animationKey);
        }
        timeline.insertKey(animationKey, true);
        animationKey.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        animation.rebuildAnimation();
    }

    public static void keyIkConstraint(IkConstraintModel ikConstraintModel) {
        if (!ikConstraintModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = ikConstraintModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getIkConstraintTimeline(ikConstraintModel.targetBone, ikConstraintModel);
        AnimationKey key = new AnimationKey(timeline);
        key.setMix(ikConstraintModel.animateMix);
        key.setSoftness(ikConstraintModel.animateSoftness);
        key.setBendDirection(ikConstraintModel.animateBendDirection);
        key.setStretch(ikConstraintModel.animateStretch);
        key.setCompress(ikConstraintModel.animateCompress);
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey animationKey = timeline.findKeyAtTime(key.time);
        if (animationKey != null) {
            key.copyCurve(animationKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        animation.rebuildAnimation();
    }

    public static void keyTransformConstraint(TransformConstraintModel transformConstraintModel) {
        if (!transformConstraintModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = transformConstraintModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getTransformConstraintTimeline(transformConstraintModel.targetBone, transformConstraintModel);
        AnimationKey key = new AnimationKey(timeline);
        key.setRotateMix(transformConstraintModel.animateRotateMix);
        key.setTranslateMix(transformConstraintModel.animateTranslateMix);
        key.setScaleMix(transformConstraintModel.animateScaleMix);
        key.setShearMix(transformConstraintModel.animateShearMix);
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        animation.rebuildAnimation();
    }

    public static void keyPathPosition(PathConstraintModel pathConstraintModel) {
        if (!pathConstraintModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = pathConstraintModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getPathPositionTimeline(pathConstraintModel.targetSlot.bone, pathConstraintModel);
        AnimationKey key = new AnimationKey(timeline);
        key.setPathValue(pathConstraintModel.animatePosition);
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        animation.rebuildAnimation();
    }

    public static void keyPathSpacing(PathConstraintModel pathConstraintModel) {
        if (!pathConstraintModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = pathConstraintModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getPathSpacingTimeline(pathConstraintModel.targetSlot.bone, pathConstraintModel);
        AnimationKey key = new AnimationKey(timeline);
        key.setPathValue(pathConstraintModel.animateSpacing);
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        animation.rebuildAnimation();
    }

    public static void keyPathMix(PathConstraintModel pathConstraintModel) {
        if (!pathConstraintModel.active) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = pathConstraintModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getPathMixTimeline(pathConstraintModel.targetSlot.bone, pathConstraintModel);
        AnimationKey key = new AnimationKey(timeline);
        key.setRotateMix(pathConstraintModel.animateRotateMix);
        key.setTranslateMix(pathConstraintModel.animateTranslateMix);
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        animation.rebuildAnimation();
    }

    public static void keySlotColor(SlotModel slotModel) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        AnimationModel animation = slotModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return;
        }
        TimelineModel timeline = animation.getTwoColorTimeline(slotModel.bone, slotModel);
        AnimationKey key = new AnimationKey(timeline);
        key.color.set(slotModel.animateColor);
        if (slotModel.hasDarkColor) {
            key.darkColor.set(slotModel.animatedDarkColor);
        } else {
            key.darkColor.set(Color.BLACK);
        }
        key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        AnimationKey existingKey = timeline.findKeyAtTime(key.time);
        if (existingKey != null) {
            key.copyCurve(existingKey);
        } else {
            BezierCurveSplitter.splitNeighborCurve(timeline, key);
        }
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        animation.rebuildAnimation();
    }

    public static void keySlotAttachments(Array<? extends EditorModelBase> slots) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        UnstableOrderedSet<TimelineGroupModel> changedGroups = new UnstableOrderedSet<>();
        UnstableOrderedSet<AnimationModel> changedAnimations = new UnstableOrderedSet<>();
        int slotCount = slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slotModel = (SlotModel)slots.get(j);
            AnimationModel animation = slotModel.skeleton.getSelectedAnimation(true);
            if (animation == null) continue;
            TimelineModel timeline = animation.getAttachmentTimeline(slotModel.bone, slotModel);
            AnimationKey key = new AnimationKey(timeline);
            key.attachmentModel = slotModel.animateAttachment;
            key.time = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
            timeline.insertKey(key, true);
            changedGroups.add(key.timelineGroupModel);
            changedAnimations.add(key.timelineGroupModel.animation);
        }
        for (TimelineGroupModel group : changedGroups) {
            group.refreshTimeline();
        }
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateToolbar();
        for (AnimationModel animation : changedAnimations) {
            animation.rebuildAnimation();
        }
    }

    public static void keyDrawOrder(SkeletonModel skeletonModel) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        TimelineModel timeline = skeletonModel.getSelectedAnimation(true).getDrawOrderTimeline();
        AnimationKey key = timeline.findKeyAtTime(frame);
        if (key == null) {
            key = new AnimationKey(timeline);
        } else {
            UndoManager.beginAndRecord(key);
        }
        key.time = frame;
        key.drawOrderOffsets = SkeletonSlotLookup.computeOffsets(skeletonModel.slots, skeletonModel.drawOrder, new Array<>());
        timeline.insertKey(key, true);
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
        ModelUiBridge.updateDrawOrderNodes(skeletonModel);
    }

    public static void keyEvent(EventModel event) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        boolean isSelectedEvent = EditorGlobals.tree.selectedEventModel == event;
        TimelineModel timeline = event.skeleton.getSelectedAnimation(true).getEventTimeline(event);
        AnimationKey key = timeline.findKeyAtTime(frame);
        if (key == null) {
            key = new AnimationKey(timeline);
        } else {
            UndoManager.beginAndRecord(key);
        }
        key.time = frame;
        if (EditorGlobals.tree.eventKey != null && isSelectedEvent) {
            key.eventKey = EditorGlobals.tree.eventKey;
            key.eventKey.setEventModel(EditorGlobals.tree.eventModel);
        } else {
            key.eventKey = new EventKey();
            key.eventKey.setEventModel(isSelectedEvent ? EditorGlobals.tree.eventModel : event);
        }
        key.eventKey.eventModel = event;
        timeline.insertKey(key, true);
        if (isSelectedEvent) {
            EditorGlobals.tree.resetEventEditState();
        }
        EditorGlobals.editor.activeAnimationsDirty = true;
        key.timelineGroupModel.refreshTimeline();
        ModelUiBridge.rebuildDopesheetRows();
    }
}
