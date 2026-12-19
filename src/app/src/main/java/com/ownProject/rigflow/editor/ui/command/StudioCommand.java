package com.ownProject.rigflow.editor.ui.command;

import java.util.Objects;

/**
 * Immutable descriptor for an executable entry in the RigFlow Studio Command Palette.
 */
public record StudioCommand(
        String id,
        String category,
        String title,
        String subtitle,
        String shortcut,
        String searchText,
        Runnable action) {

    public static final String CAT_ACTION = "ACTION";
    public static final String CAT_VIEW = "VIEW";
    public static final String CAT_PRESET = "PRESET";
    public static final String CAT_BONE = "BONE";
    public static final String CAT_SLOT = "SLOT";
    public static final String CAT_ATTACHMENT = "ATTACH";
    public static final String CAT_ANIMATION = "ANIM";
    public static final String CAT_SKIN = "SKIN";
    public static final String CAT_CONSTRAINT = "CONSTRAINT";
    public static final String CAT_EVENT = "EVENT";
    public static final String CAT_PLUGIN = "PLUGIN";

    public StudioCommand {
        id = id == null ? "" : id;
        category = category == null ? "" : category;
        title = title == null ? "" : title;
        subtitle = subtitle == null ? "" : subtitle;
        shortcut = shortcut == null ? "" : shortcut;
        searchText = searchText == null ? "" : searchText;
        Objects.requireNonNull(action, "action must not be null");
    }
}
