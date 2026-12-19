package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraint;

public class PathConstraintSpacingTimeline extends PathConstraintPositionTimeline {
    public PathConstraintSpacingTimeline(int frameCount) {
        super(frameCount);
    }

    @Override
    public int getPropertyId() {
        return (TimelineType.PATH_CONSTRAINT_SPACING - 1 << 24) + this.pathConstraintIndex;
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
                    pathConstraint.spacing = pathConstraint.pathConstraintData.spacing;
                    return;
                case first:
                    pathConstraint.spacing += (pathConstraint.pathConstraintData.spacing - pathConstraint.spacing) * alpha;
            }
            return;
        }
        float spacing;
        if (time >= frames[frames.length - 2]) {
            spacing = frames[frames.length - 1];
        } else {
            int frame = Animation.binarySearch(frames, time, 2);
            spacing = frames[frame - 1];
            float frameTime = frames[frame];
            time = this.getCurvePercent(frame / 2 - 1, 1.0f - (time - frameTime) / (frames[frame - 2] - frameTime));
            spacing += (frames[frame + 1] - spacing) * time;
        }
        pathConstraint.spacing = blend == MixBlend.setup ? pathConstraint.pathConstraintData.spacing + (spacing - pathConstraint.pathConstraintData.spacing) * alpha : (pathConstraint.spacing += (spacing - pathConstraint.spacing) * alpha);
    }
}

