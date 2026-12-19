package org.rigflow.editor.model;

import org.rigflow.editor.runtime.animation.EventData;
import org.rigflow.editor.runtime.animation.SkeletonEvent;

public final class MutableSkeletonEvent extends SkeletonEvent {
    public EventKey eventKey;

    public MutableSkeletonEvent(EventKey key) {
        super(0.0f, new EventData(""));
        this.eventKey = key;
    }

    /** The event time the runtime timeline applies (SkeletonEvent.time is protected, read in its own package). */
    public void setTime(float time) {
        this.time = time;
    }
}

