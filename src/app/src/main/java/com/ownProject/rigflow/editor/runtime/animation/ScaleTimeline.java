package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class ScaleTimeline extends TranslateTimeline {
    public ScaleTimeline(int frameCount) {
        super(frameCount);
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.SCALE - 1 << 24) + this.boneIndex;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction) {
        Bone bone = skeleton.bones.get(this.boneIndex);
        if (!bone.active) {
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            switch (blend) {
                case setup:
                    bone.scaleX = bone.boneData.scaleX;
                    bone.scaleY = bone.boneData.scaleY;
                    return;
                case first:
                    bone.scaleX += (bone.boneData.scaleX - bone.scaleX) * alpha;
                    bone.scaleY += (bone.boneData.scaleY - bone.scaleY) * alpha;
            }
            return;
        }
        float baseY;
        float scaleY;
        float scaleX;
        if (time >= frames[frames.length - 3]) {
            scaleX = frames[frames.length - 2] * bone.boneData.scaleX;
            scaleY = frames[frames.length - 1] * bone.boneData.scaleY;
        } else {
            int frame = Animation.binarySearch(frames, time, 3);
            scaleX = frames[frame - 2];
            scaleY = frames[frame - 1];
            baseY = frames[frame];
            time = this.getCurvePercent(frame / 3 - 1, 1.0f - (time - baseY) / (frames[frame - 3] - baseY));
            scaleX = (scaleX + (frames[frame + 1] - scaleX) * time) * bone.boneData.scaleX;
            scaleY = (scaleY + (frames[frame + 2] - scaleY) * time) * bone.boneData.scaleY;
        }
        if (alpha == 1.0f) {
            if (blend == MixBlend.add) {
                bone.scaleX += scaleX - bone.boneData.scaleX;
                bone.scaleY += scaleY - bone.boneData.scaleY;
            } else {
                bone.scaleX = scaleX;
                bone.scaleY = scaleY;
            }
        } else if (direction == MixDirection.out) {
            switch (blend) {
                case setup:
                    float setupBaseX = bone.boneData.scaleX;
                    baseY = bone.boneData.scaleY;
                    bone.scaleX = setupBaseX + (Math.abs(scaleX) * Math.signum(setupBaseX) - setupBaseX) * alpha;
                    bone.scaleY = baseY + (Math.abs(scaleY) * Math.signum(baseY) - baseY) * alpha;
                    break;
                case first: 
                case replace:
                    float currentBaseX = bone.scaleX;
                    baseY = bone.scaleY;
                    bone.scaleX = currentBaseX + (Math.abs(scaleX) * Math.signum(currentBaseX) - currentBaseX) * alpha;
                    bone.scaleY = baseY + (Math.abs(scaleY) * Math.signum(baseY) - baseY) * alpha;
                    break;
                case add:
                    float addBaseX = bone.scaleX;
                    baseY = bone.scaleY;
                    bone.scaleX = addBaseX + (Math.abs(scaleX) * Math.signum(addBaseX) - bone.boneData.scaleX) * alpha;
                    bone.scaleY = baseY + (Math.abs(scaleY) * Math.signum(baseY) - bone.boneData.scaleY) * alpha;
            }
        } else {
            switch (blend) {
                case setup:
                    float setupSignedX = Math.abs(bone.boneData.scaleX) * Math.signum(scaleX);
                    baseY = Math.abs(bone.boneData.scaleY) * Math.signum(scaleY);
                    bone.scaleX = setupSignedX + (scaleX - setupSignedX) * alpha;
                    bone.scaleY = baseY + (scaleY - baseY) * alpha;
                    break;
                case first: 
                case replace:
                    float currentSignedX = Math.abs(bone.scaleX) * Math.signum(scaleX);
                    baseY = Math.abs(bone.scaleY) * Math.signum(scaleY);
                    bone.scaleX = currentSignedX + (scaleX - currentSignedX) * alpha;
                    bone.scaleY = baseY + (scaleY - baseY) * alpha;
                    break;
                case add:
                    float signX = Math.signum(scaleX);
                    baseY = Math.signum(scaleY);
                    bone.scaleX = Math.abs(bone.scaleX) * signX + (scaleX - Math.abs(bone.boneData.scaleX) * signX) * alpha;
                    bone.scaleY = Math.abs(bone.scaleY) * baseY + (scaleY - Math.abs(bone.boneData.scaleY) * baseY) * alpha;
            }
        }
    }
}

