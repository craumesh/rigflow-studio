package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.hotkey.HotkeyCategory;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Extensible runtime view descriptor for dockable panels registered dynamically
 * by plugins or feature modules alongside {@link EditorView}.
 */
public record WorkspaceViewDescriptor(
        String id,
        String displayName,
        String modeId,
        HotkeyCategory category,
        Supplier<Actor> actorFactory) {

    public WorkspaceViewDescriptor {
        Objects.requireNonNull(id, "id must not be null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("view id must not be blank");
        }
        Objects.requireNonNull(displayName, "displayName must not be null");
        if (displayName.isBlank()) {
            throw new IllegalArgumentException("displayName must not be blank");
        }
        Objects.requireNonNull(actorFactory, "actorFactory must not be null");
        id = id.trim();
        modeId = (modeId == null || modeId.isBlank()) ? WorkspaceModeDescriptor.BOTH.id() : modeId.trim();
        category = category != null ? category : HotkeyCategory.tools;
    }

    public boolean isAvailableInMode(String activeModeId) {
        if (WorkspaceModeDescriptor.BOTH.id().equalsIgnoreCase(this.modeId)) {
            return true;
        }
        if (activeModeId == null || activeModeId.isBlank()) {
            return false;
        }
        return this.modeId.equalsIgnoreCase(activeModeId.trim());
    }

    public String normalizedKey() {
        return this.id.toLowerCase(Locale.ROOT);
    }
}
