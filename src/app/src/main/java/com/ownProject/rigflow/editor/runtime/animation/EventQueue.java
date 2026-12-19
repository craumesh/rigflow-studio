package com.ownProject.rigflow.editor.runtime.animation;
import com.badlogic.gdx.utils.Array;

final class EventQueue {
    private final Array<TrackEntry> entriesToFree = new Array<>();
    boolean drainDisabled;
    private final AnimationState animationState;

    EventQueue(AnimationState animationState) {
        this.animationState = animationState;
    }

    void start(TrackEntry trackEntry) {
        this.animationState.animationsChanged = true;
    }

    void interrupt(TrackEntry trackEntry) {
    }

    void end(TrackEntry trackEntry) {
        this.animationState.animationsChanged = true;
        this.entriesToFree.add(trackEntry);
    }

    void dispose(TrackEntry trackEntry) {
        this.entriesToFree.add(trackEntry);
    }

    void complete(TrackEntry trackEntry) {
    }

    void event(TrackEntry trackEntry, SkeletonEvent skeletonEvent) {
    }

    void drain() {
        if (this.drainDisabled) {
            return;
        }
        this.drainDisabled = true;
        Array<TrackEntry> entries = this.entriesToFree;
        for (int j = 0; j < entries.size; ++j) {
            this.animationState.pool.free(entries.get(j));
        }
        entries.clear();
        this.drainDisabled = false;
    }
}

