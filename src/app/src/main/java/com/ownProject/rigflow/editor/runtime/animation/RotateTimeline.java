package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class RotateTimeline extends CurveTimeline implements BoneTimeline {
    public int boneIndex;
    public final float[] frames;

    public RotateTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount << 1];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.ROTATE - 1 << 24) + this.boneIndex;
    }

    public final void setFrame(int frameIndex, float time, float degrees) {
        this.frames[frameIndex <<= 1] = time;
        this.frames[frameIndex + 1] = degrees;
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
                    bone.rotation = bone.boneData.rotation;
                    return;
                case first:
                    float delta = bone.boneData.rotation - bone.rotation;
                    bone.rotation += (delta - (float)((16384 - (int)(16384.499999999996 - (double)(delta / 360.0f))) * 360)) * alpha;
            }
            return;
        }
        if (time >= frames[frames.length - 2]) {
            float lastRotation = frames[frames.length - 1];
            switch (blend) {
                case setup:
                    bone.rotation = bone.boneData.rotation + lastRotation * alpha;
                    break;
                case first: 
                case replace:
                    lastRotation += bone.boneData.rotation - bone.rotation;
                    lastRotation -= (float)((16384 - (int)(16384.499999999996 - (double)(lastRotation / 360.0f))) * 360);
                case add:
                    bone.rotation += lastRotation * alpha;
            }
            return;
        }
        int frame = Animation.binarySearch(frames, time, 2);
        float prevRotation = frames[frame - 1];
        float frameTime = frames[frame];
        time = this.getCurvePercent((frame >> 1) - 1, 1.0f - (time - frameTime) / (frames[frame - 2] - frameTime));
        float rotation = frames[frame + 1] - prevRotation;
        rotation = prevRotation + (rotation - (float)((16384 - (int)(16384.499999999996 - (double)(rotation / 360.0f))) * 360)) * time;
        switch (blend) {
            case setup:
                bone.rotation = bone.boneData.rotation + (rotation - (float)((16384 - (int)(16384.499999999996 - (double)(rotation / 360.0f))) * 360)) * alpha;
                break;
            case first: 
            case replace:
                rotation += bone.boneData.rotation - bone.rotation;
            case add:
                bone.rotation += (rotation - (float)((16384 - (int)(16384.499999999996 - (double)(rotation / 360.0f))) * 360)) * alpha;
        }
    }
}

