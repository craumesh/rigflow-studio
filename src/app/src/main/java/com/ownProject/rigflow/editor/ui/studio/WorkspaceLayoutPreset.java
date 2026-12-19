package com.ownProject.rigflow.editor.ui.studio;

import java.util.Locale;

/**
 * Built-in workspace split presets for RigFlow's 3-column Studio architecture.
 */
public enum WorkspaceLayoutPreset {
    STUDIO_3COL("studio", "Studio", "3-column Outliner, Viewport, and Inspector", 0.72f, 0.31f, 0.38f),
    ANIMATION("animation", "Animation", "Wide Timeline with Outliner and Inspector", 0.74f, 0.28f, 0.44f),
    FOCUS_CANVAS("focus", "Focus", "Expanded Viewport with compact Inspector", 0.78f, 0.24f, 0.34f);

    public final String id;
    public final String displayName;
    public final String description;
    public final float outerSplitAmount;
    public final float leftCenterSplitAmount;
    public final float animateTimelineSplitAmount;

    WorkspaceLayoutPreset(String id, String displayName, String description,
                          float outerSplitAmount, float leftCenterSplitAmount, float animateTimelineSplitAmount) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.outerSplitAmount = outerSplitAmount;
        this.leftCenterSplitAmount = leftCenterSplitAmount;
        this.animateTimelineSplitAmount = animateTimelineSplitAmount;
    }

    public static WorkspaceLayoutPreset findById(String id) {
        if (id == null || id.isBlank()) {
            return STUDIO_3COL;
        }
        String normalized = id.trim().toLowerCase(Locale.ROOT);
        for (WorkspaceLayoutPreset preset : values()) {
            if (preset.id.equals(normalized) || preset.name().toLowerCase(Locale.ROOT).equals(normalized)) {
                return preset;
            }
        }
        return STUDIO_3COL;
    }
}
