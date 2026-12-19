package org.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.runtime.Skeleton;

public interface Timeline {
    void apply(Skeleton skeleton, float lastTime, float time, Array<SkeletonEvent> events, float alpha, MixBlend blend, MixDirection direction);

    int getPropertyId();
}

