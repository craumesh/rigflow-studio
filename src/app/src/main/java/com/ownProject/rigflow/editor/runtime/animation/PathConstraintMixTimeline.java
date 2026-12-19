package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraint;

public class PathConstraintMixTimeline extends CurveTimeline {
    public int pathConstraintIndex;
    public final float[] frames;

    public PathConstraintMixTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount * 3];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.PATH_CONSTRAINT_MIX - 1 << 24) + this.pathConstraintIndex;
    }

    public final void setFrame(int frameIndex, float time, float rotateMix, float translateMix) {
        this.frames[frameIndex *= 3] = time;
        this.frames[frameIndex + 1] = rotateMix;
        this.frames[frameIndex + 2] = translateMix;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction) {
        PathConstraint pathConstraint = (PathConstraint)skeleton.pathConstraints.get(this.pathConstraintIndex);
        if (!pathConstraint.active) {
            return;
        }
        float[] frames = this.frames;
        if (time < frames[0]) {
            switch (blend) {
                case setup:
                    pathConstraint.rotateMix = pathConstraint.pathConstraintData.rotateMix;
                    pathConstraint.translateMix = pathConstraint.pathConstraintData.translateMix;
                    return;
                case first:
                    pathConstraint.rotateMix += (pathConstraint.pathConstraintData.rotateMix - pathConstraint.rotateMix) * alpha;
                    pathConstraint.translateMix += (pathConstraint.pathConstraintData.translateMix - pathConstraint.translateMix) * alpha;
            }
            return;
        }
        float rotate;
        float translate;
        if (time >= frames[frames.length - 3]) {
            rotate = frames[frames.length - 2];
            translate = frames[frames.length - 1];
        } else {
            int frame = Animation.binarySearch(frames, time, 3);
            rotate = frames[frame - 2];
            translate = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 3 - 1, 1.0f - (time - frameTime) / (frames[frame - 3] - frameTime));
            rotate += (frames[frame + 1] - rotate) * time;
            translate += (frames[frame + 2] - translate) * time;
        }
        if (blend == MixBlend.setup) {
            pathConstraint.rotateMix = pathConstraint.pathConstraintData.rotateMix + (rotate - pathConstraint.pathConstraintData.rotateMix) * alpha;
            pathConstraint.translateMix = pathConstraint.pathConstraintData.translateMix + (translate - pathConstraint.pathConstraintData.translateMix) * alpha;
        } else {
            pathConstraint.rotateMix += (rotate - pathConstraint.rotateMix) * alpha;
            pathConstraint.translateMix += (translate - pathConstraint.translateMix) * alpha;
        }
    }
}

