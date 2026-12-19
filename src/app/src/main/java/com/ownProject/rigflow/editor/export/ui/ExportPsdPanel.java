package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportPsd;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class ExportPsdPanel extends ExportImagePanel {
    EditorSelectBox<String> encodingSelectBox;
    Label compressionTypeHintLabel;
    private EditorCheckBox transparentCheckBox;
    NumericSlider compressionSlider;
    Label compressionHintLabel;

    public ExportPsdPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox, EditorGlobals.localize("Export PSD"), ".psd", true, false, true, true);
        this.encodingSelectBox = new EditorSelectBox<>(true);
        this.encodingSelectBox.setItems("RAW", "RLE", "ZLIB");
        this.compressionTypeHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        this.transparentCheckBox = new EditorCheckBox(EditorGlobals.localize("Transparent"));
        this.backgroundColorButton.setAlphaEnabled(true);
        this.compressionSlider = new NumericSlider("compression", 1.0f, 9.0f, 1.0f);
        this.compressionSlider.isIntegerOnly = true;
        this.compressionHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        new EditorTooltip(this.encodingSelectBox, EditorGlobals.localizeTooltip("The encoding used for image data"));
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
        this.encodingSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String text = encodingSelectBox.getSelection().first();
                if (text.equals("RAW")) {
                    compressionTypeHintLabel.setText(EditorGlobals.localize("Fast, huge"));
                } else if (text.equals("RLE")) {
                    compressionTypeHintLabel.setText(EditorGlobals.localize("Fast, small (default)"));
                } else if (text.equals("ZLIB")) {
                    compressionTypeHintLabel.setText(EditorGlobals.localize("Slow, very small"));
                }
            }
        });
        this.encodingSelectBox.addListener(this.changeListener);
        this.transparentCheckBox.addListener(this.changeListener);
        this.rebuildOptions();
        this.resetToDefaults();
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.encodingSelectBox.setSelected("RLE");
        this.transparentCheckBox.setChecked(true);
        this.compressionSlider.setValue(6.0f);
    }

    @Override
    public void rebuildOptions() {
        super.rebuildOptions();
        this.add(EditorGlobals.localize("Encoding:"));
        this.add(EditorGlobals.rowTable(5, this.encodingSelectBox, this.compressionTypeHintLabel)).row();
        this.add(EditorGlobals.localize("Background:"));
        Table backgroundRow = EditorGlobals.rowTable(5, this.transparentCheckBox);
        if (!this.transparentCheckBox.isChecked()) {
            backgroundRow.add(this.backgroundColorButton);
        }
        this.add(backgroundRow).row();
        if (this.encodingSelectBox.getSelection().first().equals("ZLIB")) {
            this.add(EditorGlobals.localize("Compression:"));
            this.add(EditorGlobals.rowTable(5, this.compressionSlider, this.compressionHintLabel)).row();
        }
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
            this.add(EditorGlobals.localize("FPS:"));
            this.add(EditorGlobals.rowTable(5, this.fpsSlider, this.compressionTypeHintLabel)).row();
            this.add(EditorGlobals.localize("Playback:"));
            this.add(this.includeLastFrameCheckBox).row();
        }
        this.exportDialog.resizeToFit();
        this.restoreFocus();
        this.updatingUi = true;
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportPsd settings = new ExportPsd();
        this.fillExportImage(settings);
        EditorSelectBox<String> editorSelectBox = this.encodingSelectBox;
        settings.encoding = editorSelectBox.getSelection().first();
        settings.background = this.transparentCheckBox.isChecked() ? null : new Color(this.backgroundColor);
        settings.compression = (int)this.compressionSlider.value;
        return settings;
    }

    @Override
    public void applyExportSettings(ExportSettings exportSettings) {
        ExportPsd exportPsd = (ExportPsd)exportSettings;
        ExportPsdPanel exportPsdPanel = this;
        super.loadExportImage(exportPsd);
        exportPsdPanel.transparentCheckBox.setChecked(exportPsd.background == null);
        exportPsdPanel.compressionSlider.setValue(exportPsd.compression);
    }
}

