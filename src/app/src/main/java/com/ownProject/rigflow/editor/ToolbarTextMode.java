package com.ownProject.rigflow.editor;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public enum ToolbarTextMode {
    show(EditorGlobals.localize("Show")),
    hide(EditorGlobals.localize("Hide")),
    auto(EditorGlobals.localize("Automatic"));

    private String itemName;

    private ToolbarTextMode(String displayName) {
        this.itemName = displayName;
    }

    public final String toString() {
        return this.itemName;
    }
}

