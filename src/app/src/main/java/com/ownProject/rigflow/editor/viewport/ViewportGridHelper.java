package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.GhostingPrefs;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DopesheetTimeline;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.EditorSlot;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.AttachmentModelSource;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;

public final class ViewportGridHelper {
    private LineRenderer lineRenderer;
    private Color tintColor = new Color();
    private Color solidFillColor = new Color();
    private FloatArray ghostFrames = new FloatArray();
    private FloatArray keyframeDistances = new FloatArray();
    private FloatArray motionVertices = new FloatArray();

    public ViewportGridHelper() {
        this.lineRenderer = EditorGlobals.viewport.lineRenderer;
    }

    public void drawGhosting(SkeletonModel skeletonModel, boolean onTop) {
        if (!EditorGlobals.editor.animateMode) {
            return;
        }
        GhostingPrefs ghostingPrefs = EditorGlobals.prefs.ghosting;
        if (ghostingPrefs.onTop != onTop) {
            return;
        }
        AnimationModel selectedAnimation = skeletonModel.getSelectedAnimation(true);
        if (selectedAnimation == null) {
            return;
        }
        float duration = EditorGlobals.editor.getMaxAnimationDuration();
        if (duration <= 0.0f) {
            return;
        }
        EditorGlobals.viewport.clippingStats.collectStats = false;
        boolean isLooping = ghostingPrefs.loop && EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked();
        boolean isAnchored = ghostingPrefs.anchor;
        float currentFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        currentFrame = !isLooping ? (isAnchored ? Math.min(currentFrame, duration + ghostingPrefs.framesStep - 1.0E-4f) : Math.min(currentFrame, duration + ghostingPrefs.framesStep)) : Math.min(currentFrame, duration);
        float stepOffsetX = ghostingPrefs.offsetX * ghostingPrefs.framesStep;
        float stepOffsetY = ghostingPrefs.offsetY * ghostingPrefs.framesStep;
        float anchorRemainder;
        float anchorOffsetBeforeY;
        float anchorOffsetBeforeX;
        float anchorOffsetAfterY;
        float anchorOffsetAfterX;
        if (isAnchored) {
            anchorRemainder = currentFrame % ghostingPrefs.framesStep;
            currentFrame -= anchorRemainder;
            anchorOffsetAfterX = anchorRemainder * ghostingPrefs.offsetX;
            anchorOffsetAfterY = anchorRemainder * ghostingPrefs.offsetY;
            anchorOffsetBeforeX = anchorRemainder * ghostingPrefs.offsetX;
            anchorOffsetBeforeY = anchorRemainder * ghostingPrefs.offsetY;
        } else {
            anchorOffsetAfterX = 0.0f;
            anchorOffsetAfterY = 0.0f;
            anchorOffsetBeforeX = 0.0f;
            anchorOffsetBeforeY = 0.0f;
        }
        float frame;
        int index;
        if (ghostingPrefs.showFramesBefore && ghostingPrefs.framesStep != 0.0f) {
            this.ghostFrames.size = 0;
            int beforeStepCount = (int)(ghostingPrefs.framesBefore / ghostingPrefs.framesStep);
            frame = currentFrame;
            if (!isAnchored) {
                frame -= ghostingPrefs.framesStep;
            }
            for (index = 0; index < beforeStepCount; ++index) {
                if (frame < 0.0f) {
                    if (!isLooping) break;
                    frame += duration;
                }
                this.ghostFrames.add(frame);
                frame -= ghostingPrefs.framesStep;
                if (this.ghostFrames.size >= 200) break;
            }
            index = this.ghostFrames.size;
            for (int j = index - 1; j >= 0; --j) {
                frame = this.ghostFrames.get(j);
                float fade = beforeStepCount == 1 ? 1.0f : 1.0f - (float)j / (float)(beforeStepCount - 1);
                if (fade < 0.0f) continue;
                this.tintColor.set(ghostingPrefs.framesBeforeTint).a *= 0.4f + 0.6f * fade;
                float offsetX = -stepOffsetX * j - anchorOffsetBeforeX;
                float offsetY = -stepOffsetY * j - anchorOffsetBeforeY;
                if (!isAnchored) {
                    offsetX -= stepOffsetX;
                    offsetY -= stepOffsetY;
                }
                this.drawGhostPose(selectedAnimation, frame, this.tintColor, ghostingPrefs.framesFill, ghostingPrefs.framesOutline, offsetX, offsetY);
            }
        }
        if (ghostingPrefs.showFramesCurrent) {
            this.tintColor.set(ghostingPrefs.framesBeforeTint);
            this.drawGhostPose(selectedAnimation, Math.min(EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame, duration), this.tintColor, ghostingPrefs.framesFill, ghostingPrefs.framesOutline, 0.0f, 0.0f);
        }
        if (ghostingPrefs.showFramesAfter && ghostingPrefs.framesStep != 0.0f) {
            this.ghostFrames.size = 0;
            int afterStepCount = (int)(ghostingPrefs.framesAfter / ghostingPrefs.framesStep);
            frame = currentFrame;
            for (index = 0; index < afterStepCount; ++index) {
                frame += ghostingPrefs.framesStep;
                if (frame > duration) {
                    if (!isLooping) break;
                    frame -= duration;
                }
                this.ghostFrames.add(frame);
                if (this.ghostFrames.size >= 200) break;
            }
            for (index = this.ghostFrames.size - 1; index >= 0; --index) {
                frame = this.ghostFrames.get(index);
                float fadeFactor = 1.0f - (afterStepCount == 1 ? 0.0f : index / (afterStepCount - 1.0f));
                if (fadeFactor < 0.0f) continue;
                this.tintColor.set(ghostingPrefs.framesAfterTint).a *= 0.4f + 0.6f * fadeFactor;
                this.drawGhostPose(selectedAnimation, frame, this.tintColor, ghostingPrefs.framesFill, ghostingPrefs.framesOutline, stepOffsetX * (index + 1) - anchorOffsetAfterX, stepOffsetY * (index + 1) - anchorOffsetAfterY);
            }
        }
        if ((ghostingPrefs.showKeyframesBefore || ghostingPrefs.showKeyframesAfter) && ghostingPrefs.keyframesStep != 0.0f) {
            this.drawKeyframesBefore(selectedAnimation, ghostingPrefs, duration, isLooping);
            this.drawKeyframesAfter(selectedAnimation, ghostingPrefs, duration, isLooping);
        }
        if (ghostingPrefs.showMotionVectorsBefore || ghostingPrefs.showMotionVectorsAfter) {
            Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
            EditorGlobals.viewport.lineRenderer.begin();
            if (isAnchored) {
                anchorRemainder = currentFrame % ghostingPrefs.framesStep;
                currentFrame += anchorRemainder;
                currentFrame -= currentFrame % ghostingPrefs.motionVectorsBeforeStep;
                currentFrame += ghostingPrefs.motionVectorsBeforeStep;
            }
        }
        if (ghostingPrefs.showMotionVectorsBefore) {
            this.drawMotionVectors(selectedAnimation, true, currentFrame - ghostingPrefs.motionVectorsBeforeStep, duration, ghostingPrefs.motionVectorsBeforeTint);
        }
        if (ghostingPrefs.showMotionVectorsAfter) {
            this.drawMotionVectors(selectedAnimation, false, currentFrame + ghostingPrefs.motionVectorsAfterStep, duration, ghostingPrefs.motionVectorsAfterTint);
        }
        if (ghostingPrefs.showMotionVectorsBefore || ghostingPrefs.showMotionVectorsAfter) {
            EditorGlobals.viewport.lineRenderer.end();
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        EditorGlobals.viewport.clippingStats.collectStats = true;
    }

    private void drawMotionVectors(AnimationModel animation, boolean isBefore, float targetFrame, float duration, Color color) {
        SkeletonModel skeleton = animation.skeleton;
        Color endColor = EditorGlobals.tempColor(color).premultiplyAlpha();
        Color startColor = EditorGlobals.altTempColor(endColor);
        endColor.a *= 0.75f;
        startColor.a *= 0.5f;
        GhostingPrefs ghostingPrefs = EditorGlobals.prefs.ghosting;
        boolean isLooping = ghostingPrefs.loop && EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked();
        float threshold = ghostingPrefs.motionVectorsThreshold;
        if (targetFrame < 0.0f) {
            if (!isLooping) {
                return;
            }
            for (int wrapStep = 0; wrapStep < 100; ++wrapStep) {
                targetFrame += duration;
                if (targetFrame >= 0.0f) break;
            }
        }
        if (targetFrame > duration) {
            if (!isLooping) {
                targetFrame = duration;
            } else {
                for (int wrapStep = 0; wrapStep < 100; ++wrapStep) {
                    targetFrame -= duration;
                    if (targetFrame <= duration) break;
                }
            }
        }
        skeleton.previewSkeleton.setPosition(0.0f, 0.0f);
        skeleton.previewSkeleton.setToSetupPose();
        animation.applyAtFrame(targetFrame, false, skeleton.previewSkeleton);
        this.filterGhostAttachments(skeleton);
        Array<SlotModel> drawOrder = skeleton.drawOrder;
        int slotCount = drawOrder.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slotModel = drawOrder.get(j);
            if (!slotModel.bone.active) continue;
            AttachmentModel resolvedAttachment = slotModel.getResolvedAttachment();
            if (resolvedAttachment instanceof VertexAttachmentModel) {
                if (resolvedAttachment instanceof MeshAttachmentModel ? !EditorGlobals.prefs.showRegions : !EditorGlobals.prefs.showOthers) continue;
                VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)resolvedAttachment;
                Attachment attachment = slotModel.previewSlot.attachment;
                if (!(attachment instanceof AttachmentModelSource) || ((AttachmentModelSource)attachment).getAttachmentModel() != resolvedAttachment) continue;
                VertexAttachment vertexAttachment = (VertexAttachment)attachment;
                this.motionVertices.size = 0;
                int worldVerticesLength = vertexAttachment.worldVerticesLength;
                if (worldVerticesLength == 0) continue;
                this.motionVertices.setSize(worldVerticesLength);
                vertexAttachment.computeWorldVertices(slotModel.previewSlot, 0, worldVerticesLength, this.motionVertices.items, 0, 2);
                int startIndex = 0;
                int vertexStep = 2;
                if (vertexAttachmentModel instanceof PathAttachmentModel) {
                    startIndex = 2;
                    vertexStep = 6;
                }
                int vertexArraySize = vertexAttachmentModel.worldVertices.size;
                for (int k = startIndex; k < vertexArraySize; k += vertexStep) {
                    float ghostX = this.motionVertices.get(k);
                    float ghostY = this.motionVertices.get(k + 1);
                    float currentX = vertexAttachmentModel.worldVertices.get(k);
                    float currentY = vertexAttachmentModel.worldVertices.get(k + 1);
                    if (MathUtils.isEqual(ghostX, currentX, threshold) && MathUtils.isEqual(ghostY, currentY, threshold)) continue;
                    if (isBefore) {
                        EditorGlobals.viewport.arrowRenderer.drawArrow(ghostX, ghostY, currentX, currentY, startColor, endColor);
                        continue;
                    }
                    EditorGlobals.viewport.arrowRenderer.drawArrow(currentX, currentY, ghostX, ghostY, startColor, endColor);
                }
                continue;
            }
            if (!(resolvedAttachment instanceof RegionAttachmentModel) || !EditorGlobals.prefs.showRegions) continue;
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)resolvedAttachment;
            Attachment attachment = slotModel.previewSlot.attachment;
            if (!(attachment instanceof AttachmentModelSource) || ((AttachmentModelSource)attachment).getAttachmentModel() != resolvedAttachment) continue;
            RegionAttachment regionAttachment = (RegionAttachment)attachment;
            this.motionVertices.size = 0;
            this.motionVertices.setSize(8);
            EditorSlot previewSlot = slotModel.previewSlot;
            regionAttachment.computeWorldVertices(previewSlot.bone, this.motionVertices.items, 0, 2);
            for (int k = 0; k < 8; k += 2) {
                float ghostX = this.motionVertices.get(k);
                float ghostY = this.motionVertices.get(k + 1);
                float currentX = regionAttachmentModel.worldVertices[k];
                float currentY = regionAttachmentModel.worldVertices[k + 1];
                if (MathUtils.isEqual(ghostX, currentX, threshold) && MathUtils.isEqual(ghostY, currentY, threshold)) continue;
                if (isBefore) {
                    EditorGlobals.viewport.arrowRenderer.drawArrow(ghostX, ghostY, currentX, currentY, startColor, endColor);
                    continue;
                }
                EditorGlobals.viewport.arrowRenderer.drawArrow(currentX, currentY, ghostX, ghostY, startColor, endColor);
            }
        }
    }

    private void drawKeyframesBefore(AnimationModel animation, GhostingPrefs ghostingPrefs, float duration, boolean isLooping) {
        if (!ghostingPrefs.showKeyframesBefore) {
            return;
        }
        float frame = Math.min(EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame, duration);
        float prevKeyFrame = this.findKeyframeAtOrBefore(frame, duration);
        if (prevKeyFrame == -1.0f) {
            prevKeyFrame = 0.0f;
        }
        float initialDistance = frame - prevKeyFrame;
        frame = prevKeyFrame;
        int keyIndex = this.findKeyframeIndexAtOrAfter(frame);
        if (keyIndex > 0) {
            keyIndex = (int)(keyIndex % ghostingPrefs.keyframesStep);
            float keyDelta = this.distanceToPreviousKeyframe(frame, keyIndex, duration, isLooping);
            frame -= keyDelta;
            initialDistance += keyDelta;
        }
        float distance = 0.0f;
        if (EditorGlobals.isEqual(frame, Math.min(EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame, duration), 0.001f)) {
            float keyDelta = this.distanceToPreviousKeyframe(frame, (int)ghostingPrefs.keyframesStep, duration, isLooping);
            if (keyDelta != -1.0f) {
                distance += keyDelta;
                frame -= keyDelta;
                if (frame < 0.0f) {
                    frame += duration;
                }
            }
        }
        this.ghostFrames.size = 0;
        this.keyframeDistances.size = 0;
        while (this.ghostFrames.size < 200) {
            this.ghostFrames.add(frame);
            this.keyframeDistances.add(distance);
            float stepDelta = this.distanceToPreviousKeyframe(frame, (int)ghostingPrefs.keyframesStep, duration, isLooping);
            if (stepDelta == -1.0f) break;
            distance += stepDelta;
            if (distance > ghostingPrefs.keyframesBefore - ghostingPrefs.keyframesStep) break;
            frame -= stepDelta;
            if (!(frame < 0.0f)) continue;
            frame += duration;
        }
        int ghostCount = this.ghostFrames.size;
        for (int j = ghostCount - 1; j >= 0; --j) {
            float ghostFrame = this.ghostFrames.get(j);
            float ghostDistance = this.keyframeDistances.get(j) + initialDistance;
            float alpha = 1.0f - ghostDistance / ghostingPrefs.keyframesBefore;
            if (ghostCount == 1) {
                alpha = 1.0f;
            }
            if (alpha < 0.0f) continue;
            this.tintColor.set(ghostingPrefs.keyframesBeforeTint).a *= 0.4f + 0.6f * alpha;
            this.drawGhostPose(animation, ghostFrame, this.tintColor, ghostingPrefs.keyframesFill, ghostingPrefs.keyframesOutline, -ghostingPrefs.offsetX * ghostDistance, -ghostingPrefs.offsetY * ghostDistance);
        }
    }

    private void drawKeyframesAfter(AnimationModel animation, GhostingPrefs ghostingPrefs, float duration, boolean isLooping) {
        if (!ghostingPrefs.showKeyframesAfter) {
            return;
        }
        float frame = Math.min(EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame, duration);
        float nextKeyFrame = this.findKeyframeAtOrAfter(frame, duration);
        if (nextKeyFrame == -1.0f) {
            nextKeyFrame = duration;
        }
        float initialDistance = nextKeyFrame - frame;
        frame = nextKeyFrame;
        int keyIndex = this.findKeyframeIndexAtOrAfter(frame);
        if (keyIndex > 0) {
            int stepOffset = (int)(keyIndex % ghostingPrefs.keyframesStep);
            if (stepOffset > 0) {
                float keyDelta = this.distanceToNextKeyframe(frame, (int)(ghostingPrefs.keyframesStep - stepOffset), duration, isLooping);
                if (keyDelta == -1.0f) {
                    return;
                }
                frame += keyDelta;
                if (frame > duration) {
                    frame -= duration;
                }
                initialDistance += keyDelta;
            }
        }
        float distance = 0.0f;
        if (EditorGlobals.isEqual(frame, Math.min(EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame, duration), 0.001f)) {
            float keyDelta = this.distanceToNextKeyframe(frame, (int)ghostingPrefs.keyframesStep, duration, isLooping);
            if (keyDelta != -1.0f) {
                distance += keyDelta;
                frame += keyDelta;
                if (frame > duration) {
                    frame -= duration;
                }
            }
        }
        this.ghostFrames.size = 0;
        this.keyframeDistances.size = 0;
        if (this.findKeyframeAtOrAfter(frame, duration) != -1.0f) {
            while (this.ghostFrames.size < 200) {
                this.keyframeDistances.add(distance);
                this.ghostFrames.add(frame);
                float stepDelta = this.distanceToNextKeyframe(frame, (int)ghostingPrefs.keyframesStep, duration, isLooping);
                if (stepDelta == -1.0f) break;
                distance += stepDelta;
                if (distance > ghostingPrefs.keyframesAfter - ghostingPrefs.keyframesStep) break;
                if (stepDelta == 0.0f) {
                    if (this.findKeyframeAfter(frame, duration) != -1.0f) continue;
                    frame = this.findKeyframeAtOrAfter(0.0f, duration);
                    continue;
                }
                frame += stepDelta;
                if (!(frame > duration)) continue;
                frame -= duration;
            }
        }
        int ghostCount = this.ghostFrames.size;
        for (int j = ghostCount - 1; j >= 0; --j) {
            float ghostFrame = this.ghostFrames.get(j);
            float ghostDistance = this.keyframeDistances.get(j) + initialDistance;
            float alpha = 1.0f - ghostDistance / ghostingPrefs.keyframesAfter;
            if (ghostCount == 1) {
                alpha = 1.0f;
            }
            if (alpha < 0.0f) continue;
            this.tintColor.set(ghostingPrefs.keyframesAfterTint).a *= 0.4f + 0.6f * alpha;
            this.drawGhostPose(animation, ghostFrame, this.tintColor, ghostingPrefs.keyframesFill, ghostingPrefs.keyframesOutline, ghostingPrefs.offsetX * ghostDistance, ghostingPrefs.offsetY * ghostDistance);
        }
    }

    private float distanceToPreviousKeyframe(float frame, int steps, float duration, boolean isLooping) {
        float prevFrame = frame;
        float totalDistance = 0.0f;
        for (int j = 0; j < steps; ++j) {
            frame = this.findKeyframeBefore(frame, duration);
            if (frame == -1.0f) {
                totalDistance += prevFrame;
                if (!isLooping) {
                    return -1.0f;
                }
                frame = this.findKeyframeBefore(duration, duration);
                totalDistance += duration - frame;
            } else {
                totalDistance += prevFrame - frame;
            }
            prevFrame = frame;
        }
        return totalDistance;
    }

    private float distanceToNextKeyframe(float frame, int steps, float duration, boolean isLooping) {
        float prevFrame = frame;
        float totalDistance = 0.0f;
        for (int j = 0; j < steps; ++j) {
            float beforeWrapFrame = frame;
            frame = this.findKeyframeAfter(frame, duration);
            if (frame == -1.0f) {
                totalDistance += duration - prevFrame;
                if (!isLooping) {
                    return -1.0f;
                }
                frame = this.findKeyframeAtOrAfter(0.0f, duration);
                if (beforeWrapFrame == frame) {
                    return -1.0f;
                }
                totalDistance += frame;
            } else {
                totalDistance += frame - prevFrame;
            }
            prevFrame = frame;
        }
        return totalDistance;
    }

    private void drawGhostPose(AnimationModel animationModel, float frame, Color color, GhostingFillMode ghostingFillMode, GhostingOutlineMode ghostingOutlineMode, float offsetX, float offsetY) {
        SkeletonModel skeletonModel = animationModel.skeleton;
        skeletonModel.previewSkeleton.setPosition(offsetX, offsetY);
        skeletonModel.previewSkeleton.setToSetupPose();
        animationModel.applyAtFrame(frame, false, skeletonModel.previewSkeleton);
        this.filterGhostAttachments(skeletonModel);
        if (ghostingFillMode == GhostingFillMode.Images) {
            skeletonModel.previewSkeleton.color.set(EditorGlobals.viewport.isSkeletonDimmed(skeletonModel) ? ViewportRenderer.DIMMED_SKELETON_COLOR : Color.WHITE).mul(color);
            EditorGlobals.viewport.clippingStats.drawSkeleton(skeletonModel.previewSkeleton, (Attachment)null, false);
        } else if (ghostingFillMode == GhostingFillMode.Solid) {
            this.solidFillColor.set(color);
            if (ghostingOutlineMode != GhostingOutlineMode.None) {
                this.solidFillColor.a = (float)(this.solidFillColor.a * 0.2);
            }
            EditorGlobals.viewport.clippingStats.drawSkeletonSolidFill(this.solidFillColor, skeletonModel.previewSkeleton, 0.5f);
        }
        if (ghostingOutlineMode == GhostingOutlineMode.Silhouette) {
            EditorGlobals.viewport.clippingStats.drawSkeletonSilhouetteOutline(color, skeletonModel.previewSkeleton, 1.0f);
        } else if (ghostingOutlineMode == GhostingOutlineMode.Xray) {
            EditorGlobals.viewport.clippingStats.drawSkeletonXrayOutline(color, skeletonModel.previewSkeleton, 1.0f);
        }
        this.lineRenderer.flush();
    }

    private void filterGhostAttachments(SkeletonModel skeletonModel) {
        Array<Slot> slots = skeletonModel.previewSkeleton.slots;
        int slotCount = slots.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = slots.get(j);
            if (slot.attachment == null) continue;
            for (SlotModel slotModel : skeletonModel.slots) {
                if (slotModel.previewSlot == slot) {
                    if (EditorGlobals.prefs.ghosting.selection.notEmpty() && !EditorGlobals.prefs.ghosting.selection.contains(slotModel.bone)) {
                        if (!(slot.attachment instanceof ClippingAttachment)) {
                            slot.setAttachment(null);
                        }
                    }
                    if (slotModel.visible) break;
                    slot.setAttachment(null);
                    break;
                }
            }
        }
    }

    private int findKeyframeIndexAtOrAfter(float frame) {
        if (frame == 0.0f) {
            return 0;
        }
        DopesheetTimeline dopesheetTimeline = EditorGlobals.ui.dopesheet.dopesheet.timeline;
        if (dopesheetTimeline.keyTimes.isEmpty()) {
            return 0;
        }
        int keyCount = dopesheetTimeline.keyTimes.size;
        for (int j = 0; j < keyCount; ++j) {
            float keyTime = dopesheetTimeline.keyTimes.get(j);
            if (!(keyTime >= frame)) continue;
            return j;
        }
        return 0;
    }

    private float findKeyframeAtOrAfter(float frame, float maxFrame) {
        if (frame == -1.0f) {
            return -1.0f;
        }
        DopesheetTimeline dopesheetTimeline = EditorGlobals.ui.dopesheet.dopesheet.timeline;
        if (dopesheetTimeline.keyTimes.isEmpty()) {
            return -1.0f;
        }
        int keyCount = dopesheetTimeline.keyTimes.size;
        for (int j = 0; j < keyCount; ++j) {
            float keyTime = dopesheetTimeline.keyTimes.get(j);
            if (!(keyTime >= frame)) continue;
            if (keyTime > maxFrame) {
                return -1.0f;
            }
            return keyTime;
        }
        return -1.0f;
    }

    private float findKeyframeAfter(float frame, float maxFrame) {
        if (frame == -1.0f) {
            return -1.0f;
        }
        DopesheetTimeline dopesheetTimeline = EditorGlobals.ui.dopesheet.dopesheet.timeline;
        if (dopesheetTimeline.keyTimes.isEmpty()) {
            return -1.0f;
        }
        int keyCount = dopesheetTimeline.keyTimes.size;
        for (int j = 0; j < keyCount; ++j) {
            float keyTime = dopesheetTimeline.keyTimes.get(j);
            if (!(keyTime > frame)) continue;
            if (keyTime > maxFrame) {
                return -1.0f;
            }
            return keyTime;
        }
        return -1.0f;
    }

    private float findKeyframeAtOrBefore(float frame, float maxFrame) {
        if (frame == -1.0f) {
            return -1.0f;
        }
        DopesheetTimeline dopesheetTimeline = EditorGlobals.ui.dopesheet.dopesheet.timeline;
        if (dopesheetTimeline.keyTimes.isEmpty()) {
            return -1.0f;
        }
        int index = dopesheetTimeline.keyTimes.size - 1;
        if (dopesheetTimeline.keyTimes.peek() > maxFrame) {
            --index;
        }
        while (index >= 0) {
            float keyTime = dopesheetTimeline.keyTimes.get(index);
            if (keyTime <= frame) {
                return keyTime;
            }
            --index;
        }
        return -1.0f;
    }

    private float findKeyframeBefore(float frame, float maxFrame) {
        if (frame == -1.0f) {
            return -1.0f;
        }
        DopesheetTimeline dopesheetTimeline = EditorGlobals.ui.dopesheet.dopesheet.timeline;
        if (dopesheetTimeline.keyTimes.isEmpty()) {
            return -1.0f;
        }
        int index = dopesheetTimeline.keyTimes.size - 1;
        if (dopesheetTimeline.keyTimes.peek() > maxFrame) {
            --index;
        }
        while (index >= 0) {
            float keyTime = dopesheetTimeline.keyTimes.get(index);
            if (keyTime < frame) {
                return keyTime;
            }
            --index;
        }
        return -1.0f;
    }
}

