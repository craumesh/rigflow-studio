package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public final class CachedBezierCurveTimeline extends CurveTimeline {
    private float lastCx1;
    private float lastCy1;
    private float lastCx2;
    private float lastCy2;

    public CachedBezierCurveTimeline(int frameCount) {
        super(frameCount);
    }

    @Override
    public void setCurve(int frame, float cx1, float cy1, float cx2, float cy2) {
        if (cx1 != this.lastCx1 || cy1 != this.lastCy1 || cx2 != this.lastCx2 || cy2 != this.lastCy2) {
            this.lastCx1 = cx1;
            this.lastCy1 = cy1;
            this.lastCx2 = cx2;
            this.lastCy2 = cy2;
            super.setCurve(frame, cx1, cy1, cx2, cy2);
        }
    }

    @Override
    public void setLinear(int frame) {
        this.lastCx1 = Float.MAX_VALUE;
        super.setLinear(frame);
    }

    @Override
    public void setStepped(int frame) {
        this.lastCx1 = Float.MAX_VALUE;
        super.setStepped(frame);
    }

    @Override
    public int getPropertyId() {
        return 0;
    }

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend mixBlend, MixDirection mixDirection) {
    }
}

