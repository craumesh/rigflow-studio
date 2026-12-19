package com.ownProject.rigflow.editor.ui.settings;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.Dopesheet;

enum SettingsSection {
    Version(EditorGlobals.localize("Version")),
    Application(EditorGlobals.localize("Application")),
    Files(EditorGlobals.localize("Files")),
    General(EditorGlobals.localize("General")),
    Graphics(EditorGlobals.localize("Graphics")),
    Dopesheet(EditorGlobals.localize("Dopesheet"));

    String itemName;

    private SettingsSection(String itemName) {
        this.itemName = itemName;
    }
}

