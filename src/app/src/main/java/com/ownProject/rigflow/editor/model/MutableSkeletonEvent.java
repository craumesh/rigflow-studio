package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.animation.EventData;
import com.ownProject.rigflow.editor.runtime.animation.SkeletonEvent;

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

