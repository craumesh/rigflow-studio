package com.ownProject.rigflow.editor.validation;

import java.util.Objects;

/**
 * Structured diagnostic finding produced by {@link RigValidator}.
 */
public record RigIssue(
        Severity severity,
        Category category,
        String targetName,
        String message,
        String fixLabel,
        Runnable autoFix) {

    public enum Severity {
        ERROR, WARNING, INFO
    }

    public enum Category {
        SKELETON, MESH_WEIGHTS, MESH_TOPOLOGY, SLOTS, ANIMATION
    }

    public RigIssue {
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(category, "category must not be null");
        targetName = targetName == null ? "" : targetName;
        message = message == null ? "" : message;
        fixLabel = fixLabel == null ? "" : fixLabel;
    }

    public boolean isFixable() {
        return this.autoFix != null;
    }
}
