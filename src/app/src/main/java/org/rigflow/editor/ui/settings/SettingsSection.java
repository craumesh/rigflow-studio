package org.rigflow.editor.ui.settings;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.dopesheet.Dopesheet;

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

