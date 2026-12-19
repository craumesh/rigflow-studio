package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.RigMath;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Slot;

public class DrawOrderTimeline implements Timeline {
    public final float[] frames;
    public final int[][] intValues;

    public DrawOrderTimeline(int frameCount) {
        if (frameCount <= 0) {
            throw new IllegalArgumentException("frameCount must be > 0: " + frameCount);
        }
        this.frames = new float[frameCount];
        this.intValues = new int[frameCount][];
    }

    @Override
    public int getPropertyId() {
        return TimelineType.DRAW_ORDER - 1 << 24;
    }

    public final void setFrame(int frameIndex, float time, int[] drawOrder) {
        this.frames[frameIndex] = time;
        this.intValues[frameIndex] = drawOrder;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend mixBlend, MixDirection mixDirection) {
        Array<Slot> drawOrder = skeleton.drawOrder;
        Array<Slot> slots = skeleton.slots;
        if (mixDirection == MixDirection.out && mixBlend == MixBlend.setup) {
            RigMath.copyArray(slots.items, 0, drawOrder.items, 0, slots.size);
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            if (mixBlend == MixBlend.setup || mixBlend == MixBlend.first) {
                RigMath.copyArray(slots.items, 0, drawOrder.items, 0, slots.size);
            }
            return;
        }
        int frame = time >= frames[frames.length - 1] ? frames.length - 1 : Animation.binarySearch(frames, time) - 1;
        int[] drawOrderToSetupIndex = this.intValues[frame];
        if (drawOrderToSetupIndex == null) {
            RigMath.copyArray(slots.items, 0, drawOrder.items, 0, slots.size);
        } else {
            int count = drawOrderToSetupIndex.length;
            for (int j = 0; j < count; ++j) {
                drawOrder.set(j, slots.get(drawOrderToSetupIndex[j]));
            }
        }
    }
}

