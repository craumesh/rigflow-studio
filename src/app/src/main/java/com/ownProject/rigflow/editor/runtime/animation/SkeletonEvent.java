package com.ownProject.rigflow.editor.runtime.animation;

public class SkeletonEvent {
    public EventData eventData;
    public int intValue;
    public float floatValue;
    public String text;
    public float volume;
    public float balance;
    protected float time;

    public SkeletonEvent(float eventTime, EventData data) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        this.time = eventTime;
        this.eventData = data;
    }

    public String toString() {
        return this.eventData.name;
    }
}

