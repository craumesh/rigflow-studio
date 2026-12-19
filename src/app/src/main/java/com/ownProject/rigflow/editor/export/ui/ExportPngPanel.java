package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.ui.filebrowser.FilePathField;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class ExportPngPanel extends ExportImagePanel {
    private EditorCheckBox transparentCheckBox;
    NumericSlider compressionSlider;
    Label compressionHintLabel;

    public ExportPngPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox, EditorGlobals.localize("Export PNG"), ".png", false, false, true, false);
        this.transparentCheckBox = new EditorCheckBox(EditorGlobals.localize("Transparent"));
        this.backgroundColorButton.setAlphaEnabled(true);
        this.compressionSlider = new NumericSlider("compression", 1.0f, 9.0f, 1.0f);
        this.compressionSlider.isIntegerOnly = true;
        this.compressionHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        new EditorTooltip(this.transparentCheckBox, EditorGlobals.localizeTooltip("Use a transparent background"));
        new EditorTooltip(this.compressionSlider, EditorGlobals.localizeTooltip("Higher compression makes smaller files but takes longer to export"));
        this.compressionSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                switch ((int)compressionSlider.value) {
                    case 1:
                        compressionHintLabel.setText(EditorGlobals.localize("None (fastest)"));
                        break;
                    case 2:
                        compressionHintLabel.setText(EditorGlobals.localize("Low"));
                        break;
                    case 3:
                        compressionHintLabel.setText(EditorGlobals.localize("Low"));
                        break;
                    case 4:
                        compressionHintLabel.setText(EditorGlobals.localize("Low"));
                        break;
                    case 5:
                        compressionHintLabel.setText(EditorGlobals.localize("Medium"));
                        break;
                    case 6:
                        compressionHintLabel.setText(EditorGlobals.localize("Medium (default)"));
                        break;
                    case 7:
                        compressionHintLabel.setText(EditorGlobals.localize("High"));
                        break;
                    case 8:
                        compressionHintLabel.setText(EditorGlobals.localize("High"));
                        break;
                    case 9:
                        compressionHintLabel.setText(EditorGlobals.localize("Maximum (slowest)"));
                }
            }
        });
        this.transparentCheckBox.addListener(this.changeListener);
        this.rebuildOptions();
        this.resetToDefaults();
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.transparentCheckBox.setChecked(true);
        this.compressionSlider.setValue(6.0f);
    }

    @Override
    public void rebuildOptions() {
        super.rebuildOptions();
        this.add(EditorGlobals.localize("Background:"));
        Table backgroundRow = EditorGlobals.rowTable(5, this.transparentCheckBox);
        if (!this.transparentCheckBox.isChecked()) {
            backgroundRow.add(this.backgroundColorButton);
        }
        this.add(backgroundRow).row();
        this.add(EditorGlobals.localize("Compression:"));
        this.add(EditorGlobals.rowTable(5, this.compressionSlider, this.compressionHintLabel)).row();
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
            this.add(EditorGlobals.localize("FPS:"));
            this.add(EditorGlobals.rowTable(5, this.fpsSlider, this.compressionHintLabel)).row();
            this.add(EditorGlobals.localize("Playback:"));
            this.add(this.includeLastFrameCheckBox).row();
        }
        this.add(EditorGlobals.localize("Texture atlas:"));
        this.add(EditorGlobals.rowTable(5, this.packCheckBox, this.packSettingsButton)).row();
        if (this.packCheckBox.isChecked()) {
            this.fileOutputField.extension = EditorGlobals.prefs.texturePacker.atlasExtension;
            this.fileOutputField.extraExtensions.clear();
        } else {
            this.fileOutputField.extension = ".png";
            this.fileOutputField.extraExtensions.clear();
            this.fileOutputField.extraExtensions.add(EditorGlobals.prefs.texturePacker.atlasExtension);
        }
        FilePathField fileOutputField = this.fileOutputField;
        this.fileOutputField.setPath(this.fileOutputField.normalizePath(fileOutputField.textField.getText()));
        this.singleFileOutputField.extraExtensions.clear();
        this.singleFileOutputField.extraExtensions.add(EditorGlobals.prefs.texturePacker.atlasExtension);
        this.exportDialog.resizeToFit();
        this.restoreFocus();
        this.updatingUi = true;
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportPng settings = new ExportPng();
        this.fillExportImage(settings);
        settings.background = this.transparentCheckBox.isChecked() ? null : new Color(this.backgroundColor);
        settings.compression = (int)this.compressionSlider.value;
        if (this.packCheckBox.isChecked()) {
            settings.packAtlas = settings.packAtlas = new RigflowPackerSettings(EditorGlobals.prefs.texturePacker);
        }
        return settings;
    }

    @Override
    public void applyExportSettings(ExportSettings exportSettings) {
        ExportPng exportPng = (ExportPng)exportSettings;
        ExportPngPanel exportPngPanel = this;
        super.loadExportImage(exportPng);
        exportPngPanel.transparentCheckBox.setChecked(exportPng.background == null);
        exportPngPanel.compressionSlider.setValue(exportPng.compression);
        if (exportPng.packAtlas != null) {
            EditorGlobals.prefs.texturePacker = exportPng.packAtlas;
            exportPngPanel.packCheckBox.setChecked(true);
        } else {
            exportPngPanel.packCheckBox.setChecked(false);
        }
    }
}

