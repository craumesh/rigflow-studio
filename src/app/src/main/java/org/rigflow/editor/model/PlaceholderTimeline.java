package org.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.animation.MixBlend;
import org.rigflow.editor.runtime.animation.MixDirection;
import org.rigflow.editor.runtime.animation.SkeletonEvent;
import org.rigflow.editor.runtime.animation.Timeline;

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

