package com.ownProject.rigflow.editor.ui.pane;

import com.ownProject.rigflow.editor.action.ActionContextFlags;
import java.util.Objects;

/**
 * Extensible workspace mode descriptor bridging RigFlow's core modes (setup/animate/both)
 * and runtime-registered custom studio modes.
 */
public record WorkspaceModeDescriptor(
        String id,
        String displayName,
        int contextFlag,
        boolean supportsTimeline) {

    public static final WorkspaceModeDescriptor SETUP =
            new WorkspaceModeDescriptor("setup", "Setup", ActionContextFlags.SETUP, false);
    public static final WorkspaceModeDescriptor ANIMATE =
            new WorkspaceModeDescriptor("animate", "Animate", ActionContextFlags.ANIMATE, true);
    public static final WorkspaceModeDescriptor BOTH =
            new WorkspaceModeDescriptor("both", "Shared", ActionContextFlags.BOTH, true);

    public WorkspaceModeDescriptor {
        Objects.requireNonNull(id, "id must not be null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("mode id must not be blank");
        }
        Objects.requireNonNull(displayName, "displayName must not be null");
        id = id.trim();
        displayName = displayName.isBlank() ? id : displayName;
    }

    public boolean isBuiltIn() {
        return SETUP.id.equalsIgnoreCase(this.id)
                || ANIMATE.id.equalsIgnoreCase(this.id)
                || BOTH.id.equalsIgnoreCase(this.id);
    }
}
