package com.ownProject.rigflow.editor;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public enum ToolbarPosition {
    left(EditorGlobals.localize("Left")),
    center(EditorGlobals.localize("Center")),
    right(EditorGlobals.localize("Right"));

    private String itemName;

    private ToolbarPosition(String displayName) {
        this.itemName = displayName;
    }

    public final String toString() {
        return this.itemName;
    }
}

