package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraint;

public class IkConstraintTimeline extends CurveTimeline {
    public int ikConstraintIndex;
    public final float[] frames;

    public IkConstraintTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount * 6];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.IK_CONSTRAINT - 1 << 24) + this.ikConstraintIndex;
    }

    public final void setFrame(int frameIndex, float time, float mix, float softness, int bendDirection, boolean compress, boolean stretch) {
        this.frames[frameIndex *= 6] = time;
        this.frames[frameIndex + 1] = mix;
        this.frames[frameIndex + 2] = softness;
        this.frames[frameIndex + 3] = bendDirection;
        this.frames[frameIndex + 4] = compress ? 1.0f : 0.0f;
        this.frames[frameIndex + 5] = stretch ? 1.0f : 0.0f;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction) {
        IkConstraint ikConstraint = (IkConstraint)skeleton.ikConstraints.get(this.ikConstraintIndex);
        if (!ikConstraint.active) {
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            switch (blend) {
                case setup:
                    ikConstraint.mix = ikConstraint.ikConstraintData.mix;
                    ikConstraint.softness = ikConstraint.ikConstraintData.softness;
                    ikConstraint.bendDirection = ikConstraint.ikConstraintData.bendDirection;
                    ikConstraint.compress = ikConstraint.ikConstraintData.shouldCompress;
                    ikConstraint.stretch = ikConstraint.ikConstraintData.shouldStretch;
                    return;
                case first:
                    ikConstraint.mix += (ikConstraint.ikConstraintData.mix - ikConstraint.mix) * alpha;
                    ikConstraint.softness += (ikConstraint.ikConstraintData.softness - ikConstraint.softness) * alpha;
                    ikConstraint.bendDirection = ikConstraint.ikConstraintData.bendDirection;
                    ikConstraint.compress = ikConstraint.ikConstraintData.shouldCompress;
                    ikConstraint.stretch = ikConstraint.ikConstraintData.shouldStretch;
            }
            return;
        }
        if (time >= frames[frames.length - 6]) {
            if (blend == MixBlend.setup) {
                ikConstraint.mix = ikConstraint.ikConstraintData.mix + (frames[frames.length - 5] - ikConstraint.ikConstraintData.mix) * alpha;
                ikConstraint.softness = ikConstraint.ikConstraintData.softness + (frames[frames.length - 4] - ikConstraint.ikConstraintData.softness) * alpha;
                if (direction == MixDirection.out) {
                    ikConstraint.bendDirection = ikConstraint.ikConstraintData.bendDirection;
                    ikConstraint.compress = ikConstraint.ikConstraintData.shouldCompress;
                    ikConstraint.stretch = ikConstraint.ikConstraintData.shouldStretch;
                } else {
                    ikConstraint.bendDirection = (int)frames[frames.length - 3];
                    ikConstraint.compress = frames[frames.length - 2] != 0.0f;
                    ikConstraint.stretch = frames[frames.length - 1] != 0.0f;
                }
            } else {
                ikConstraint.mix += (frames[frames.length - 5] - ikConstraint.mix) * alpha;
                ikConstraint.softness += (frames[frames.length - 4] - ikConstraint.softness) * alpha;
                if (direction == MixDirection.in) {
                    ikConstraint.bendDirection = (int)frames[frames.length - 3];
                    ikConstraint.compress = frames[frames.length - 2] != 0.0f;
                    ikConstraint.stretch = frames[frames.length - 1] != 0.0f;
                }
            }
            return;
        }
        int frame = Animation.binarySearch(frames, time, 6);
        float mix = frames[frame - 5];
        float softness = frames[frame - 4];
        float frameTime = frames[frame];
        time = this.getCurvePercent(frame / 6 - 1, 1.0f - (time - frameTime) / (frames[frame - 6] - frameTime));
        if (blend == MixBlend.setup) {
            ikConstraint.mix = ikConstraint.ikConstraintData.mix + (mix + (frames[frame + 1] - mix) * time - ikConstraint.ikConstraintData.mix) * alpha;
            ikConstraint.softness = ikConstraint.ikConstraintData.softness + (softness + (frames[frame + 2] - softness) * time - ikConstraint.ikConstraintData.softness) * alpha;
            if (direction == MixDirection.out) {
                ikConstraint.bendDirection = ikConstraint.ikConstraintData.bendDirection;
                ikConstraint.compress = ikConstraint.ikConstraintData.shouldCompress;
                ikConstraint.stretch = ikConstraint.ikConstraintData.shouldStretch;
            } else {
                ikConstraint.bendDirection = (int)frames[frame - 3];
                ikConstraint.compress = frames[frame - 2] != 0.0f;
                ikConstraint.stretch = frames[frame - 1] != 0.0f;
            }
        } else {
            ikConstraint.mix += (mix + (frames[frame + 1] - mix) * time - ikConstraint.mix) * alpha;
            ikConstraint.softness += (softness + (frames[frame + 2] - softness) * time - ikConstraint.softness) * alpha;
            if (direction == MixDirection.in) {
                ikConstraint.bendDirection = (int)frames[frame - 3];
                ikConstraint.compress = frames[frame - 2] != 0.0f;
                ikConstraint.stretch = frames[frame - 1] != 0.0f;
            }
        }
    }
}

