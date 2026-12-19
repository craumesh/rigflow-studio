package com.ownProject.rigflow.editor.runtime.constraint;

public abstract class ConstraintData {
    public String name;
    public int order;
    public boolean skinRequired;

    public ConstraintData(String constraintName) {
        if (constraintName == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        this.name = constraintName;
    }

    public String toString() {
        return this.name;
    }
}

