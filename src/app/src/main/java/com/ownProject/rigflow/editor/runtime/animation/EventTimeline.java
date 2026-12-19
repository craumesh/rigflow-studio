package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class EventTimeline implements Timeline {
    public final float[] frames;
    public final SkeletonEvent[] skeletonEventArray;

    public EventTimeline(int frameCount) {
        if (frameCount <= 0) {
            throw new IllegalArgumentException("frameCount must be > 0: " + frameCount);
        }
        this.frames = new float[frameCount];
        this.skeletonEventArray = new SkeletonEvent[frameCount];
    }

    @Override
    public int getPropertyId() {
        return TimelineType.EVENT - 1 << 24;
    }

    public final void setFrame(int frameIndex, SkeletonEvent event) {
        this.frames[frameIndex] = event.time;
        this.skeletonEventArray[frameIndex] = event;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> firedEvents, float alpha, MixBlend mixBlend, MixDirection mixDirection) {
        if (firedEvents == null) {
            return;
        }
        float[] frames = this.frames;
        int frameCount = this.frames.length;
        if (lastTime > time) {
            this.apply(skeleton, lastTime, Integer.MAX_VALUE, firedEvents, alpha, mixBlend, mixDirection);
            lastTime = -1.0f;
        } else if (lastTime >= frames[frameCount - 1]) {
            return;
        }
        if (time < frames[0]) {
            return;
        }
        int frame;
        if (lastTime < frames[0]) {
            frame = 0;
        } else {
            frame = Animation.binarySearch(frames, lastTime);
            lastTime = frames[frame];
            while (frame > 0 && frames[frame - 1] == lastTime) {
                --frame;
            }
        }
        while (frame < frameCount && time >= frames[frame]) {
            firedEvents.add(this.skeletonEventArray[frame]);
            ++frame;
        }
    }
}

