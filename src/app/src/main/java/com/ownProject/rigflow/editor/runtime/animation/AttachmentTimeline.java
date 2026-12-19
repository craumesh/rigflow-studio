package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Slot;

public class AttachmentTimeline implements SlotTimeline {
    public int slotIndex;
    public final float[] frames;
    public final String[] stringArray;

    public AttachmentTimeline(int frameCount) {
        if (frameCount <= 0) {
            throw new IllegalArgumentException("frameCount must be > 0: " + frameCount);
        }
        this.frames = new float[frameCount];
        this.stringArray = new String[frameCount];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.ATTACHMENT - 1 << 24) + this.slotIndex;
    }

    public final void setFrame(int frameIndex, float time, String attachmentName) {
        this.frames[frameIndex] = time;
        this.stringArray[frameIndex] = attachmentName;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction) {
        Slot slot = (Slot)skeleton.slots.get(this.slotIndex);
        if (!slot.bone.active) {
            return;
        }
        if (direction == MixDirection.out && blend == MixBlend.setup) {
            String setupName = slot.slotData.attachmentName;
            slot.setAttachment(setupName == null ? null : skeleton.getAttachment(this.slotIndex, setupName));
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            if (blend == MixBlend.setup || blend == MixBlend.first) {
                String setupAttachmentName = slot.slotData.attachmentName;
                slot.setAttachment(setupAttachmentName == null ? null : skeleton.getAttachment(this.slotIndex, setupAttachmentName));
            }
            return;
        }
        int frameIndex = time >= frames[frames.length - 1] ? frames.length - 1 : Animation.binarySearch(frames, time) - 1;
        String attachmentName = this.stringArray[frameIndex];
        slot.setAttachment(attachmentName == null ? null : skeleton.getAttachment(this.slotIndex, attachmentName));
    }
}

