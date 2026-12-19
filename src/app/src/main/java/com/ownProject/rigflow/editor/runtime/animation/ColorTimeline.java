package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Slot;

public class ColorTimeline extends CurveTimeline implements SlotTimeline {
    public int slotIndex;
    public final float[] frames;

    public ColorTimeline(int rgba) {
        super(rgba);
        this.frames = new float[rgba * 5];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.COLOR - 1 << 24) + this.slotIndex;
    }

    public final void setFrame(int frameIndex, float time, float r, float g, float b, float a) {
        this.frames[frameIndex *= 5] = time;
        this.frames[frameIndex + 1] = r;
        this.frames[frameIndex + 2] = g;
        this.frames[frameIndex + 3] = b;
        this.frames[frameIndex + 4] = a;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction) {
        Slot slot = (Slot)skeleton.slots.get(this.slotIndex);
        if (!slot.bone.active) {
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            switch (blend) {
                case setup:
                    slot.color.set(slot.slotData.color);
                    return;
                case first:
                    Color slotColor = slot.color;
                    Color setupColor = slot.slotData.color;
                    slotColor.add((setupColor.r - slotColor.r) * alpha, (setupColor.g - slotColor.g) * alpha, (setupColor.b - slotColor.b) * alpha, (setupColor.a - slotColor.a) * alpha);
            }
            return;
        }
        int frame;
        float a;
        float b;
        float g;
        float r;
        if (time >= frames[frames.length - 5]) {
            frame = frames.length;
            r = frames[frame - 4];
            g = frames[frame - 3];
            b = frames[frame - 2];
            a = frames[frame - 1];
        } else {
            frame = Animation.binarySearch(frames, time, 5);
            r = frames[frame - 4];
            g = frames[frame - 3];
            b = frames[frame - 2];
            a = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 5 - 1, 1.0f - (time - frameTime) / (frames[frame - 5] - frameTime));
            r += (frames[frame + 1] - r) * time;
            g += (frames[frame + 2] - g) * time;
            b += (frames[frame + 3] - b) * time;
            a += (frames[frame + 4] - a) * time;
        }
        if (alpha == 1.0f) {
            slot.color.set(r, g, b, a);
        } else {
            Color color = slot.color;
            if (blend == MixBlend.setup) {
                color.set(slot.slotData.color);
            }
            color.add((r - color.r) * alpha, (g - color.g) * alpha, (b - color.b) * alpha, (a - color.a) * alpha);
        }
    }
}

