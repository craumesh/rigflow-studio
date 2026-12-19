package com.ownProject.rigflow.editor.runtime.attachment;

public abstract class Attachment {
    String name;

    public Attachment(String name) {
        if (name == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public String toString() {
        return this.name;
    }

    public abstract Attachment copy();
}

