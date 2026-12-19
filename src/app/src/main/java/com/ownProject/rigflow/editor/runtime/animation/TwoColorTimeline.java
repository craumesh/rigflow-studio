package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Slot;

public class TwoColorTimeline extends CurveTimeline implements SlotTimeline {
    public int slotIndex;
    public final float[] frames;

    public TwoColorTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount << 3];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.TWO_COLOR - 1 << 24) + this.slotIndex;
    }

    public final void setFrame(int frameIndex, float time, float r, float g, float b, float a, float darkR, float darkG, float darkB) {
        this.frames[frameIndex <<= 3] = time;
        this.frames[frameIndex + 1] = r;
        this.frames[frameIndex + 2] = g;
        this.frames[frameIndex + 3] = b;
        this.frames[frameIndex + 4] = a;
        this.frames[frameIndex + 5] = darkR;
        this.frames[frameIndex + 6] = darkG;
        this.frames[frameIndex + 7] = darkB;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend mixBlend, MixDirection mixDirection) {
        Slot slot = (Slot)skeleton.slots.get(this.slotIndex);
        if (!slot.bone.active) {
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            switch (mixBlend) {
                case setup:
                    slot.color.set(slot.slotData.color);
                    slot.darkColor.set(slot.slotData.darkColor);
                    return;
                case first:
                    Color lightColor = slot.color;
                    Color darkColor = slot.darkColor;
                    Color setupLight = slot.slotData.color;
                    Color setupDark = slot.slotData.darkColor;
                    lightColor.add((setupLight.r - lightColor.r) * alpha, (setupLight.g - lightColor.g) * alpha, (setupLight.b - lightColor.b) * alpha, (setupLight.a - lightColor.a) * alpha);
                    darkColor.add((setupDark.r - darkColor.r) * alpha, (setupDark.g - darkColor.g) * alpha, (setupDark.b - darkColor.b) * alpha, 0.0f);
            }
            return;
        }
        float darkG;
        float darkR;
        float a;
        float b;
        float g;
        float r;
        int frame;
        float darkB;
        if (time >= frames[frames.length - 8]) {
            frame = frames.length;
            r = frames[frame - 7];
            g = frames[frame - 6];
            b = frames[frame - 5];
            a = frames[frame - 4];
            darkR = frames[frame - 3];
            darkG = frames[frame - 2];
            darkB = frames[frame - 1];
        } else {
            frame = Animation.binarySearch(frames, time, 8);
            r = frames[frame - 7];
            g = frames[frame - 6];
            b = frames[frame - 5];
            a = frames[frame - 4];
            darkR = frames[frame - 3];
            darkG = frames[frame - 2];
            darkB = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 8 - 1, 1.0f - (time - frameTime) / (frames[frame - 8] - frameTime));
            r += (frames[frame + 1] - r) * time;
            g += (frames[frame + 2] - g) * time;
            b += (frames[frame + 3] - b) * time;
            a += (frames[frame + 4] - a) * time;
            darkR += (frames[frame + 5] - darkR) * time;
            darkG += (frames[frame + 6] - darkG) * time;
            darkB += (frames[frame + 7] - darkB) * time;
        }
        if (alpha == 1.0f) {
            slot.color.set(r, g, b, a);
            slot.darkColor.set(darkR, darkG, darkB, 1.0f);
        } else {
            Color slotLight = slot.color;
            Color slotDark = slot.darkColor;
            if (mixBlend == MixBlend.setup) {
                slotLight.set(slot.slotData.color);
                slotDark.set(slot.slotData.darkColor);
            }
            slotLight.add((r - slotLight.r) * alpha, (g - slotLight.g) * alpha, (b - slotLight.b) * alpha, (a - slotLight.a) * alpha);
            slotDark.add((darkR - slotDark.r) * alpha, (darkG - slotDark.g) * alpha, (darkB - slotDark.b) * alpha, 0.0f);
        }
    }
}

