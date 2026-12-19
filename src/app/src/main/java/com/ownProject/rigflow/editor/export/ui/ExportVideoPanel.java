package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportOutputType;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.ExportVideo;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public abstract class ExportVideoPanel extends ExportImagePanel {
    EditorSelectBox<String> encodingSelectBox;
    private EditorCheckBox transparentCheckBox;
    NumericSlider qualitySlider;
    NumericSlider compressionSlider;
    Label qualityHintLabel;
    Label compressionHintLabel;
    private Label audioLabel;
    private EditorCheckBox includeAudioCheckBox;

    public ExportVideoPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox, String title, String extension) {
        super(exportDialog, editorCheckBox, title, extension, true, true, false, false);
        this.encodingSelectBox = new EditorSelectBox<>(true);
        this.transparentCheckBox = new EditorCheckBox(EditorGlobals.localize("Transparent"));
        this.backgroundColorButton.setAlphaEnabled(true);
        this.qualitySlider = new NumericSlider("quality", 0.0f, 100.0f, 1.0f);
        this.qualitySlider.isIntegerOnly = true;
        this.qualityHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        this.compressionSlider = new NumericSlider("compression", 1.0f, 9.0f, 1.0f);
        this.compressionSlider.isIntegerOnly = true;
        this.compressionHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        this.fpsSlider.slider.setSnapToValues(3.0f, new float[]{12.0f, 15.0f, 24.0f, 30.0f, 48.0f, 60.0f});
        this.fpsSlider.decimals = 3;
        this.includeAudioCheckBox = new EditorCheckBox(EditorGlobals.localize("Include audio"));
        this.audioLabel = new Label(EditorGlobals.localize("PCM, 44.1 kHz, 16-bit, stereo"), EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        new EditorTooltip(this.encodingSelectBox, EditorGlobals.localizeTooltip("The encoding used for the video frames"));
        new EditorTooltip(this.transparentCheckBox, EditorGlobals.localizeTooltip("Use a transparent background"));
        new EditorTooltip(this.qualityHintLabel, EditorGlobals.localizeTooltip("Higher quality reduces compression artifacts but makes larger files"));
        new EditorTooltip(this.compressionSlider, EditorGlobals.localizeTooltip("Higher compression makes smaller files but takes longer to export"));
        new EditorTooltip(this.includeAudioCheckBox, EditorGlobals.localizeTooltip("When checked, audio events are included in the video"));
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
        this.encodingSelectBox.addListener(this.changeListener);
        this.transparentCheckBox.addListener(this.changeListener);
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.transparentCheckBox.setChecked(true);
        this.qualitySlider.setValue(70.0f);
        this.compressionSlider.setValue(6.0f);
        this.includeAudioCheckBox.setChecked(true);
    }

    @Override
    public final void rebuildOptions() {
        super.rebuildOptions();
        this.add(EditorGlobals.localize("Encoding:"));
        this.add(this.encodingSelectBox).row();
        this.add(EditorGlobals.localize("Background:"));
        Table row = EditorGlobals.rowTable(5);
        EditorSelectBox<String> encodingBox = this.encodingSelectBox;
        if (this.supportsTransparency(encodingBox.getSelection().first())) {
            row.add(this.transparentCheckBox);
            if (!this.transparentCheckBox.isChecked()) {
                row.add(this.backgroundColorButton);
            }
            this.backgroundColorButton.setAlphaEnabled(true);
        } else {
            row.add(this.backgroundColorButton);
            this.backgroundColorButton.setAlphaEnabled(false);
        }
        this.add(row).row();
        if (this.encodingSelectBox.getSelection().first().equals("JPEG")) {
            this.add(EditorGlobals.localize("Quality:"));
            this.add(EditorGlobals.rowTable(5, this.qualitySlider, this.qualityHintLabel)).row();
        } else if (this.encodingSelectBox.getSelection().first().equals("PNG")) {
            this.add(EditorGlobals.localize("Compression:"));
            this.add(EditorGlobals.rowTable(5, this.compressionSlider, this.compressionHintLabel)).row();
        }
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
            this.add(EditorGlobals.localize("FPS:"));
            this.add(EditorGlobals.rowTable(5, this.fpsSlider, this.qualityHintLabel)).row();
            this.add(EditorGlobals.localize("Playback:"));
            this.add(this.includeLastFrameCheckBox).row();
        }
        this.add(EditorGlobals.localize("Audio:"));
        row = EditorGlobals.rowTable(10, new OverlayStack(this.includeAudioCheckBox));
        row.add(this.audioLabel).padTop(-2.0f);
        this.add(row).row();
        this.exportDialog.resizeToFit();
        this.restoreFocus();
        this.updatingUi = true;
    }

    protected boolean supportsTransparency(String encoding) {
        return false;
    }

    @Override
    protected final void fillExportImage(ExportImage exportImage) {
        ExportVideo settings = (ExportVideo)exportImage;
        super.fillExportImage(settings);
        if (!settings.hasMultipleOutputs()) {
            settings.outputType = ExportOutputType.singleFile;
        }
        EditorSelectBox<String> editorSelectBox = this.encodingSelectBox;
        settings.encoding = editorSelectBox.getSelection().first();
        settings.background = this.supportsTransparency(settings.encoding) && this.transparentCheckBox.isChecked() ? null : new Color(this.backgroundColor);
        if (settings.encoding.equals("JPEG")) {
            settings.quality = (int)this.qualitySlider.value;
        } else if (settings.encoding.equals("PNG")) {
            settings.compression = (int)this.compressionSlider.value;
        }
        settings.audio = this.includeAudioCheckBox.isChecked();
    }

    @Override
    public final void applyExportSettings(ExportSettings exportSettings) {
        ExportVideo exportVideo = (ExportVideo)exportSettings;
        super.loadExportImage(exportVideo);
        this.transparentCheckBox.setChecked(exportVideo.background == null);
        this.encodingSelectBox.setSelected(exportVideo.encoding);
        if (exportVideo.encoding.equals("JPEG")) {
            this.qualitySlider.setValue(exportVideo.quality);
        } else if (exportVideo.encoding.equals("PNG")) {
            this.compressionSlider.setValue(exportVideo.compression);
        }
        this.includeAudioCheckBox.setChecked(exportVideo.audio);
    }
}

