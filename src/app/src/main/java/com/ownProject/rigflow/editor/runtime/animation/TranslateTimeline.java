package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class TranslateTimeline extends CurveTimeline implements BoneTimeline {
    public int boneIndex;
    public final float[] frames;

    public TranslateTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount * 3];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.TRANSLATE - 1 << 24) + this.boneIndex;
    }

    public final void setFrame(int frameIndex, float frameTime, float translateX, float translateY) {
        this.frames[frameIndex *= 3] = frameTime;
        this.frames[frameIndex + 1] = translateX;
        this.frames[frameIndex + 2] = translateY;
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
                    bone.x = bone.boneData.x;
                    bone.y = bone.boneData.y;
                    return;
                case first:
                    bone.x += (bone.boneData.x - bone.x) * alpha;
                    bone.y += (bone.boneData.y - bone.y) * alpha;
            }
            return;
        }
        float translateX;
        float translateY;
        if (time >= frames[frames.length - 3]) {
            translateX = frames[frames.length - 2];
            translateY = frames[frames.length - 1];
        } else {
            int frame = Animation.binarySearch(frames, time, 3);
            translateX = frames[frame - 2];
            translateY = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 3 - 1, 1.0f - (time - frameTime) / (frames[frame - 3] - frameTime));
            translateX += (frames[frame + 1] - translateX) * time;
            translateY += (frames[frame + 2] - translateY) * time;
        }
        switch (mixBlend) {
            case setup:
                bone.x = bone.boneData.x + translateX * alpha;
                bone.y = bone.boneData.y + translateY * alpha;
                break;
            case first: 
            case replace:
                bone.x += (bone.boneData.x + translateX - bone.x) * alpha;
                bone.y += (bone.boneData.y + translateY - bone.y) * alpha;
                break;
            case add:
                bone.x += translateX * alpha;
                bone.y += translateY * alpha;
        }
    }
}

