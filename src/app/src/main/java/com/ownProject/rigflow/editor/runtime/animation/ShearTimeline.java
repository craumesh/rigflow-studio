package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class ShearTimeline extends TranslateTimeline {
    public ShearTimeline(int frameCount) {
        super(frameCount);
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.SHEAR - 1 << 24) + this.boneIndex;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend mixBlend, MixDirection mixDirection) {
        Bone bone = skeleton.bones.get(this.boneIndex);
        if (!bone.active) {
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            switch (mixBlend) {
                case setup:
                    bone.shearX = bone.boneData.shearX;
                    bone.shearY = bone.boneData.shearY;
                    return;
                case first:
                    bone.shearX += (bone.boneData.shearX - bone.shearX) * alpha;
                    bone.shearY += (bone.boneData.shearY - bone.shearY) * alpha;
            }
            return;
        }
        float shearX;
        float shearY;
        if (time >= frames[frames.length - 3]) {
            shearX = frames[frames.length - 2];
            shearY = frames[frames.length - 1];
        } else {
            int frame = Animation.binarySearch(frames, time, 3);
            shearX = frames[frame - 2];
            shearY = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 3 - 1, 1.0f - (time - frameTime) / (frames[frame - 3] - frameTime));
            shearX += (frames[frame + 1] - shearX) * time;
            shearY += (frames[frame + 2] - shearY) * time;
        }
        switch (mixBlend) {
            case setup:
                bone.shearX = bone.boneData.shearX + shearX * alpha;
                bone.shearY = bone.boneData.shearY + shearY * alpha;
                break;
            case first: 
            case replace:
                bone.shearX += (bone.boneData.shearX + shearX - bone.shearX) * alpha;
                bone.shearY += (bone.boneData.shearY + shearY - bone.shearY) * alpha;
                break;
            case add:
                bone.shearX += shearX * alpha;
                bone.shearY += shearY * alpha;
        }
    }
}

