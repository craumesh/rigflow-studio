package com.ownProject.rigflow.editor.runtime.animation;

public class EventData {
    public String name;
    public int intValue;
    public float floatValue;
    public String stringValue;
    public String audioPath;
    public float volume;
    public float balance;

    public EventData(String name) {
        if (name == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        this.name = name;
    }

    public String toString() {
        return this.name;
    }
}

