package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.animation.MixBlend;
import com.ownProject.rigflow.editor.runtime.animation.MixDirection;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;
import com.ownProject.rigflow.editor.runtime.animation.Timeline;

public class PlaceholderTimeline implements Timeline {
    int intValue;
    float[] floatValues;

    @Override
    public void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction) {
    }

    @Override
    public int getPropertyId() {
        return 0;
    }
}

