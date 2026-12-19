package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;

public class TransformConstraintTimeline extends CurveTimeline {
    public int transformConstraintIndex;
    public final float[] frames;

    public TransformConstraintTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount * 5];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.TRANSFORM_CONSTRAINT - 1 << 24) + this.transformConstraintIndex;
    }

    public final void setFrame(int frameIndex, float time, float rotateMix, float translateMix, float scaleMix, float shearMix) {
        this.frames[frameIndex *= 5] = time;
        this.frames[frameIndex + 1] = rotateMix;
        this.frames[frameIndex + 2] = translateMix;
        this.frames[frameIndex + 3] = scaleMix;
        this.frames[frameIndex + 4] = shearMix;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend mixBlend, MixDirection mixDirection) {
        TransformConstraint transformConstraint = (TransformConstraint)skeleton.transformConstraints.get(this.transformConstraintIndex);
        if (!transformConstraint.active) {
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            TransformConstraintData constraintData = transformConstraint.data;
            switch (mixBlend) {
                case setup:
                    transformConstraint.rotateMix = constraintData.rotationMix;
                    transformConstraint.translateMix = constraintData.translationMix;
                    transformConstraint.scaleMix = constraintData.scaleMix;
                    transformConstraint.shearMix = constraintData.shearMix;
                    return;
                case first:
                    transformConstraint.rotateMix += (constraintData.rotationMix - transformConstraint.rotateMix) * alpha;
                    transformConstraint.translateMix += (constraintData.translationMix - transformConstraint.translateMix) * alpha;
                    transformConstraint.scaleMix += (constraintData.scaleMix - transformConstraint.scaleMix) * alpha;
                    transformConstraint.shearMix += (constraintData.shearMix - transformConstraint.shearMix) * alpha;
            }
            return;
        }
        int frame;
        float shear;
        float scale;
        float translate;
        float rotate;
        if (time >= frames[frames.length - 5]) {
            frame = frames.length;
            rotate = frames[frame - 4];
            translate = frames[frame - 3];
            scale = frames[frame - 2];
            shear = frames[frame - 1];
        } else {
            frame = Animation.binarySearch(frames, time, 5);
            rotate = frames[frame - 4];
            translate = frames[frame - 3];
            scale = frames[frame - 2];
            shear = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 5 - 1, 1.0f - (time - frameTime) / (frames[frame - 5] - frameTime));
            rotate += (frames[frame + 1] - rotate) * time;
            translate += (frames[frame + 2] - translate) * time;
            scale += (frames[frame + 3] - scale) * time;
            shear += (frames[frame + 4] - shear) * time;
        }
        if (mixBlend == MixBlend.setup) {
            TransformConstraintData data = transformConstraint.data;
            transformConstraint.rotateMix = data.rotationMix + (rotate - data.rotationMix) * alpha;
            transformConstraint.translateMix = data.translationMix + (translate - data.translationMix) * alpha;
            transformConstraint.scaleMix = data.scaleMix + (scale - data.scaleMix) * alpha;
            transformConstraint.shearMix = data.shearMix + (shear - data.shearMix) * alpha;
        } else {
            transformConstraint.rotateMix += (rotate - transformConstraint.rotateMix) * alpha;
            transformConstraint.translateMix += (translate - transformConstraint.translateMix) * alpha;
            transformConstraint.scaleMix += (scale - transformConstraint.scaleMix) * alpha;
            transformConstraint.shearMix += (shear - transformConstraint.shearMix) * alpha;
        }
    }
}

