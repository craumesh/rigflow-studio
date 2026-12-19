package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.runtime.RigMath;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;

public class DeformTimeline extends CurveTimeline implements SlotTimeline {
    public int slotIndex;
    public VertexAttachment vertexAttachment;
    public final float[] frames;
    public final float[][] frameVertices;

    public DeformTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount];
        this.frameVertices = new float[frameCount][];
    }

    @Override
    public int getPropertyId() {
        VertexAttachment attachment = this.vertexAttachment;
        return (TimelineType.DEFORM - 1 << 27) + attachment.id + this.slotIndex;
    }

    public final void setSlotIndex(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("index must be >= 0.");
        }
        this.slotIndex = index;
    }

    public final void setFrame(int frameIndex, float time, float[] vertices) {
        this.frames[frameIndex] = time;
        this.frameVertices[frameIndex] = vertices;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction) {
        Slot slot = (Slot)skeleton.slots.get(this.slotIndex);
        if (!slot.bone.active) {
            return;
        }
        Attachment slotAttachment = slot.attachment;
        if (!(slotAttachment instanceof VertexAttachment)) {
            return;
        }
        VertexAttachment slotVertexAttachment = (VertexAttachment)slotAttachment;
        if (slotVertexAttachment.deformAttachment != this.vertexAttachment) {
            return;
        }
        FloatArray deform = slot.deform;
        if (deform.size == 0) {
            blend = MixBlend.setup;
        }
        float[][] frameVertices = this.frameVertices;
        int vertexCount = this.frameVertices[0].length;
        float[] frames = this.frames;
        if (time < frames[0]) {
            switch (blend) {
                case setup:
                    deform.size = 0;
                    return;
                case first: {
                    if (alpha == 1.0f) {
                        deform.size = 0;
                        return;
                    }
                    float[] floatArray = deform.setSize(vertexCount);
                    if (slotVertexAttachment.bones == null) {
                        float[] setupVertices = slotVertexAttachment.vertices;
                        for (int j = 0; j < vertexCount; ++j) {
                            int firstIdx = j;
                            floatArray[firstIdx] = floatArray[firstIdx] + (setupVertices[j] - floatArray[j]) * alpha;
                        }
                    } else {
                        alpha = 1.0f - alpha;
                        int vertexIndex = 0;
                        while (vertexIndex < vertexCount) {
                            int scaleIdx = vertexIndex++;
                            floatArray[scaleIdx] = floatArray[scaleIdx] * alpha;
                        }
                    }
                    break;
                }
            }
            return;
        }
        float[] deformVertices = deform.setSize(vertexCount);
        if (time >= frames[frames.length - 1]) {
            float[] floatArray = frameVertices[frames.length - 1];
            if (alpha == 1.0f) {
                if (blend == MixBlend.add) {
                    if (slotVertexAttachment.bones == null) {
                        float[] vertices = slotVertexAttachment.vertices;
                        for (int j = 0; j < vertexCount; ++j) {
                            int lastAddIdx = j;
                            deformVertices[lastAddIdx] = deformVertices[lastAddIdx] + (floatArray[j] - vertices[j]);
                        }
                    } else {
                        for (int j = 0; j < vertexCount; ++j) {
                            int lastAddAbsIdx = j;
                            deformVertices[lastAddAbsIdx] = deformVertices[lastAddAbsIdx] + floatArray[j];
                        }
                    }
                } else {
                    RigMath.copyArray(floatArray, 0, deformVertices, 0, vertexCount);
                }
            } else {
                switch (blend) {
                    case setup:
                        if (slotVertexAttachment.bones == null) {
                            float[] vertices = slotVertexAttachment.vertices;
                            for (int j = 0; j < vertexCount; ++j) {
                                time = vertices[j];
                                deformVertices[j] = time + (floatArray[j] - time) * alpha;
                            }
                        } else {
                            for (int j = 0; j < vertexCount; ++j) {
                                deformVertices[j] = (floatArray[j] * alpha);
                            }
                        }
                        break;
                    case first: 
                    case replace:
                        for (int j = 0; j < vertexCount; ++j) {
                            int lastMixIdx = j;
                            deformVertices[lastMixIdx] = deformVertices[lastMixIdx] + (floatArray[j] - deformVertices[j]) * alpha;
                        }
                        break;
                    case add:
                        if (slotVertexAttachment.bones == null) {
                            float[] vertices = slotVertexAttachment.vertices;
                            for (int j = 0; j < vertexCount; ++j) {
                                int lastMixAddIdx = j;
                                deformVertices[lastMixAddIdx] = deformVertices[lastMixAddIdx] + (floatArray[j] - vertices[j]) * alpha;
                            }
                        } else {
                            for (int j = 0; j < vertexCount; ++j) {
                                int lastMixAddAbsIdx = j;
                                deformVertices[lastMixAddAbsIdx] = deformVertices[lastMixAddAbsIdx] + floatArray[j] * alpha;
                            }
                        }
                        break;
                }
            }
            return;
        }
        int frame = Animation.binarySearch(frames, time);
        float[] prevVertices = frameVertices[frame - 1];
        float[] floatArray = frameVertices[frame];
        float frameTime = frames[frame];
        time = this.getCurvePercent(frame - 1, 1.0f - (time - frameTime) / (frames[frame - 1] - frameTime));
        if (alpha == 1.0f) {
            if (blend == MixBlend.add) {
                if (slotVertexAttachment.bones == null) {
                    float[] vertices = slotVertexAttachment.vertices;
                    for (int j = 0; j < vertexCount; ++j) {
                        float prevAdd = prevVertices[j];
                        int addIdx = j;
                        deformVertices[addIdx] = deformVertices[addIdx] + (prevAdd + (floatArray[j] - prevAdd) * time - vertices[j]);
                    }
                } else {
                    for (int j = 0; j < vertexCount; ++j) {
                        float prevAddAbs = prevVertices[j];
                        int addAbsIdx = j;
                        deformVertices[addAbsIdx] = deformVertices[addAbsIdx] + (prevAddAbs + (floatArray[j] - prevAddAbs) * time);
                    }
                }
            } else {
                for (frame = 0; frame < vertexCount; ++frame) {
                    float prevReplace = prevVertices[frame];
                    deformVertices[frame] = prevReplace + (floatArray[frame] - prevReplace) * time;
                }
            }
        } else {
            switch (blend) {
                case setup:
                    if (slotVertexAttachment.bones == null) {
                        float[] vertices = slotVertexAttachment.vertices;
                        for (int j = 0; j < vertexCount; ++j) {
                            float prevSetup = prevVertices[j];
                            float setupValue = vertices[j];
                            deformVertices[j] = setupValue + (prevSetup + (floatArray[j] - prevSetup) * time - setupValue) * alpha;
                        }
                    } else {
                        for (int j = 0; j < vertexCount; ++j) {
                            float prevSetupAbs = prevVertices[j];
                            deformVertices[j] = (prevSetupAbs + (floatArray[j] - prevSetupAbs) * time) * alpha;
                        }
                    }
                    break;
                case first: 
                case replace:
                    for (frame = 0; frame < vertexCount; ++frame) {
                        float prevMix = prevVertices[frame];
                        int mixIdx = frame;
                        deformVertices[mixIdx] = deformVertices[mixIdx] + (prevMix + (floatArray[frame] - prevMix) * time - deformVertices[frame]) * alpha;
                    }
                    break;
                case add:
                    if (slotVertexAttachment.bones == null) {
                        float[] vertices = slotVertexAttachment.vertices;
                        for (int j = 0; j < vertexCount; ++j) {
                            float prevMixAdd = prevVertices[j];
                            int mixAddIdx = j;
                            deformVertices[mixAddIdx] = deformVertices[mixAddIdx] + (prevMixAdd + (floatArray[j] - prevMixAdd) * time - vertices[j]) * alpha;
                        }
                    } else {
                        for (int j = 0; j < vertexCount; ++j) {
                            float prevMixAddAbs = prevVertices[j];
                            int mixAddAbsIdx = j;
                            deformVertices[mixAddAbsIdx] = deformVertices[mixAddAbsIdx] + (prevMixAddAbs + (floatArray[j] - prevMixAddAbs) * time) * alpha;
                        }
                    }
                    break;
            }
        }
    }
}

