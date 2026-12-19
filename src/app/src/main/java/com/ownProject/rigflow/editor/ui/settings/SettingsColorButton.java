package com.ownProject.rigflow.editor.ui.settings;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;

final class SettingsColorButton extends ColorPreviewButton {
    private Label entryLabel;
    private SettingsEntry settingsEntry;
    private SettingsDialog settingsDialog;

    SettingsColorButton(SettingsDialog dialog, String title, String styleName, Label label, SettingsEntry entry) {
        super(title, styleName);
        this.settingsDialog = dialog;
        this.entryLabel = label;
        this.settingsEntry = entry;
    }

    @Override
    public void onColorCommitted() {
        this.settingsDialog.updateModifiedMarker(this.entryLabel, this.settingsEntry.prefFieldNames);
    }
}

