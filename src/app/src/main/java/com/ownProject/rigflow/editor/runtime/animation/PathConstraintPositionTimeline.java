package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraint;

public class PathConstraintPositionTimeline extends CurveTimeline {
    public int pathConstraintIndex;
    public final float[] frames;

    public PathConstraintPositionTimeline(int frameCount) {
        super(frameCount);
        this.frames = new float[frameCount << 1];
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.PATH_CONSTRAINT_POSITION - 1 << 24) + this.pathConstraintIndex;
    }

    public final void setFrame(int frameIndex, float time, float frameValue) {
        this.frames[frameIndex <<= 1] = time;
        this.frames[frameIndex + 1] = frameValue;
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
                    pathConstraint.position = pathConstraint.pathConstraintData.position;
                    return;
                case first:
                    pathConstraint.position += (pathConstraint.pathConstraintData.position - pathConstraint.position) * alpha;
            }
            return;
        }
        float position;
        if (time >= frames[frames.length - 2]) {
            position = frames[frames.length - 1];
        } else {
            int frame = Animation.binarySearch(frames, time, 2);
            position = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 2 - 1, 1.0f - (time - frameTime) / (frames[frame - 2] - frameTime));
            position += (frames[frame + 1] - position) * time;
        }
        pathConstraint.position = blend == MixBlend.setup ? pathConstraint.pathConstraintData.position + (position - pathConstraint.pathConstraintData.position) * alpha : (pathConstraint.position += (position - pathConstraint.position) * alpha);
    }
}

