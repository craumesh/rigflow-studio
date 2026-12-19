package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportJpeg;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class ExportJpegPanel extends ExportImagePanel {
    NumericSlider qualitySlider;
    Label qualityHintLabel;

    public ExportJpegPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox, EditorGlobals.localize("Export JPEG"), ".jpg", false, false, true, false);
        this.qualitySlider = new NumericSlider("quality", 0.0f, 100.0f, 1.0f);
        this.qualitySlider.isIntegerOnly = true;
        this.qualityHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        new EditorTooltip(this.qualityHintLabel, EditorGlobals.localizeTooltip("Higher quality reduces compression artifacts but makes larger files"));
        this.qualitySlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                int quality = (int)qualitySlider.value;
                if (quality == 100) {
                    qualityHintLabel.setText(EditorGlobals.localize("Maximum"));
                } else if (quality > 85) {
                    qualityHintLabel.setText(EditorGlobals.localize("Very high"));
                } else if (quality > 75) {
                    qualityHintLabel.setText(EditorGlobals.localize("High"));
                } else if (quality > 60) {
                    qualityHintLabel.setText(EditorGlobals.localize("Medium"));
                } else if (quality > 40) {
                    qualityHintLabel.setText(EditorGlobals.localize("Low"));
                } else if (quality > 20) {
                    qualityHintLabel.setText(EditorGlobals.localize("Bad"));
                } else {
                    qualityHintLabel.setText(EditorGlobals.localize("Terrible"));
                }
            }
        });
        this.rebuildOptions();
        this.resetToDefaults();
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.qualitySlider.setValue(70.0f);
    }

    @Override
    public void rebuildOptions() {
        super.rebuildOptions();
        this.add(EditorGlobals.localize("Background:"));
        this.add(this.backgroundColorButton).row();
        this.add(EditorGlobals.localize("Quality:"));
        this.add(EditorGlobals.rowTable(5, this.qualitySlider, this.qualityHintLabel)).row();
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
            this.add(EditorGlobals.localize("FPS:"));
            this.add(EditorGlobals.rowTable(5, this.fpsSlider, this.qualityHintLabel)).row();
            this.add(EditorGlobals.localize("Playback:"));
            this.add(this.includeLastFrameCheckBox).row();
        }
        this.exportDialog.resizeToFit();
        this.restoreFocus();
        this.updatingUi = true;
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportJpeg settings = new ExportJpeg();
        this.fillExportImage(settings);
        settings.quality = (int)this.qualitySlider.value;
        return settings;
    }

    @Override
    public void applyExportSettings(ExportSettings exportSettings) {
        ExportJpeg exportJpeg = (ExportJpeg)exportSettings;
        ExportJpegPanel exportJpegPanel = this;
        super.loadExportImage(exportJpeg);
        exportJpegPanel.qualitySlider.setValue(exportJpeg.quality);
    }
}

