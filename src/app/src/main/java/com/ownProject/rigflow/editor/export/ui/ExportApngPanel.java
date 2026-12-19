package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportApng;
import com.ownProject.rigflow.editor.export.ExportOutputType;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class ExportApngPanel extends ExportImagePanel {
    private EditorCheckBox transparentCheckBox;
    NumericSlider compressionSlider;
    Label compressionHintLabel;
    EditorCheckBox foreverCheckBox;
    private NumericSlider repeatSlider;

    public ExportApngPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox, EditorGlobals.localize("Export Animated PNG"), ".png", true, true, false, false);
        this.transparentCheckBox = new EditorCheckBox(EditorGlobals.localize("Transparent"));
        this.backgroundColorButton.setAlphaEnabled(true);
        this.compressionSlider = new NumericSlider("compression", 1.0f, 9.0f, 1.0f);
        this.compressionSlider.isIntegerOnly = true;
        this.compressionHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        this.foreverCheckBox = new EditorCheckBox(EditorGlobals.localize("Forever"));
        this.repeatSlider = new NumericSlider("repeat", 1.0f, 20.0f, 1.0f);
        this.repeatSlider.isIntegerOnly = true;
        this.repeatSlider.maxValue = 65535.0f;
        new EditorTooltip(this.transparentCheckBox, EditorGlobals.localizeTooltip("Use a transparent background"));
        new EditorTooltip(this.compressionSlider, EditorGlobals.localizeTooltip("Higher compression makes smaller files but takes longer to export"));
        new EditorTooltip(this.foreverCheckBox, EditorGlobals.localizeTooltip("When checked, the animation is looped continuously"));
        new EditorTooltip(this.repeatSlider, EditorGlobals.localizeTooltip("The number of times the animation is played"));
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
        this.foreverCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                includeLastFrameCheckBox.setChecked(!foreverCheckBox.isChecked());
            }
        });
        this.transparentCheckBox.addListener(this.changeListener);
        this.foreverCheckBox.addListener(this.changeListener);
        this.rebuildOptions();
        this.resetToDefaults();
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.transparentCheckBox.setChecked(true);
        this.compressionSlider.setValue(6.0f);
        this.foreverCheckBox.setChecked(true);
        this.repeatSlider.setValue(1.0f);
    }

    @Override
    public void rebuildOptions() {
        super.rebuildOptions();
        this.add(EditorGlobals.localize("Background:"));
        Table cellTable = EditorGlobals.rowTable(5, this.transparentCheckBox);
        if (!this.transparentCheckBox.isChecked()) {
            cellTable.add(this.backgroundColorButton);
        }
        this.add(cellTable).row();
        this.add(EditorGlobals.localize("Compression:"));
        this.add(EditorGlobals.rowTable(5, this.compressionSlider, this.compressionHintLabel)).row();
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
            this.add(EditorGlobals.localize("FPS:"));
            this.add(EditorGlobals.rowTable(5, this.fpsSlider, this.compressionHintLabel)).row();
            this.add(EditorGlobals.localize("Playback:"));
            Table table = EditorGlobals.rowTable(5, this.foreverCheckBox);
            if (!this.foreverCheckBox.isChecked()) {
                this.includeLastFrameCheckBox.setChecked(true);
                table.add(this.repeatSlider).growX().minWidth(0.0f);
            } else {
                table.add(this.includeLastFrameCheckBox);
            }
            this.add(table).row();
        }
        this.exportDialog.resizeToFit();
        this.restoreFocus();
        this.updatingUi = true;
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportApng settings = new ExportApng();
        this.fillExportImage(settings);
        if (!settings.hasMultipleOutputs()) {
            settings.outputType = ExportOutputType.singleFile;
        }
        settings.background = this.transparentCheckBox.isChecked() ? null : new Color(this.backgroundColor);
        settings.compression = (int)this.compressionSlider.value;
        settings.repeat = this.foreverCheckBox.isChecked() || settings.isCurrentExport() ? 0 : (int)this.repeatSlider.value;
        return settings;
    }

    @Override
    public void applyExportSettings(ExportSettings exportSettings) {
        ExportApng exportApng = (ExportApng)exportSettings;
        ExportApngPanel panel = this;
        super.loadExportImage(exportApng);
        panel.transparentCheckBox.setChecked(exportApng.background == null);
        panel.compressionSlider.setValue(exportApng.compression);
        panel.repeatSlider.setValue(exportApng.repeat);
    }
}

