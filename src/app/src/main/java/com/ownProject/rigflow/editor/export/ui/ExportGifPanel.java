package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class ExportGifPanel extends ExportImagePanel {
    private NumericSlider colorsSlider;
    private NumericSlider colorDitherSlider;
    private NumericSlider alphaThresholdSlider;
    private NumericSlider alphaDitherSlider;
    private EditorCheckBox transparentCheckBox;
    private EditorCheckBox matteCheckBox;
    NumericSlider qualitySlider;
    Label qualityHintLabel;
    EditorCheckBox foreverCheckBox;
    private NumericSlider repeatSlider;

    public ExportGifPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox, EditorGlobals.localize("Export GIF"), ".gif", true, true, true, false);
        this.colorsSlider = new NumericSlider("colors", 2.0f, 256.0f, 1.0f);
        this.colorsSlider.isIntegerOnly = true;
        this.colorsSlider.slider.setSnapToValues(8.0f, new float[]{4.0f, 8.0f, 16.0f, 32.0f, 64.0f, 128.0f});
        this.colorDitherSlider = new NumericSlider("colordither", 0.0f, 100.0f, 1.0f);
        this.colorDitherSlider.slider.setSnapToValues(4.0f, new float[]{50.0f});
        this.alphaThresholdSlider = new NumericSlider("alpha", 0.0f, 255.0f, 1.0f);
        this.alphaThresholdSlider.isIntegerOnly = true;
        this.alphaThresholdSlider.slider.setSnapToValues(8.0f, new float[]{8.0f});
        this.alphaDitherSlider = new NumericSlider("alphadither", 0.0f, 100.0f, 1.0f);
        this.alphaDitherSlider.slider.setSnapToValues(4.0f, new float[]{40.0f});
        this.transparentCheckBox = new EditorCheckBox(EditorGlobals.localize("Transparent"));
        this.matteCheckBox = new EditorCheckBox(EditorGlobals.localize("Matte"));
        this.qualitySlider = new NumericSlider("quality", 1.0f, 10.0f, 1.0f);
        this.qualitySlider.isIntegerOnly = true;
        this.qualityHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        this.fpsSlider.slider.setSnapToValues(999.0f, new float[]{1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 7.0f, 9.0f, 10.0f, 11.0f, 14.0f, 17.0f, 20.0f, 25.0f, 33.0f, 50.0f});
        this.fpsSlider.setRange(1.0f, 50.0f);
        this.fpsSlider.maxValue = 100.0f;
        this.qualityHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        this.foreverCheckBox = new EditorCheckBox(EditorGlobals.localize("Forever"));
        this.repeatSlider = new NumericSlider("repeat", 1.0f, 20.0f, 1.0f);
        this.repeatSlider.isIntegerOnly = true;
        this.repeatSlider.maxValue = 65535.0f;
        new EditorTooltip(this.colorsSlider, EditorGlobals.localizeTooltip("The maximum number of colors in the GIF"));
        new EditorTooltip(this.colorDitherSlider, EditorGlobals.localizeTooltip("Disperses colors to prevent hard edges"));
        new EditorTooltip(this.alphaThresholdSlider, EditorGlobals.localizeTooltip("Alpha values below this value are treated as 0"));
        new EditorTooltip(this.alphaDitherSlider, EditorGlobals.localizeTooltip("Disperses transparency to prevent hard edges"));
        new EditorTooltip(this.transparentCheckBox, EditorGlobals.localizeTooltip("Use a transparent background"));
        new EditorTooltip(this.matteCheckBox, EditorGlobals.localizeTooltip("Translucent pixels are made opaque using the matte color"));
        new EditorTooltip(this.qualityHintLabel, EditorGlobals.localizeTooltip("Higher quality produces better colors but takes longer to export"));
        new EditorTooltip(this.foreverCheckBox, EditorGlobals.localizeTooltip("When checked, the animation is looped continuously"));
        new EditorTooltip(this.repeatSlider, EditorGlobals.localizeTooltip("The number of times the animation is played"));
        this.qualitySlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                switch ((int)qualitySlider.value) {
                    case 1:
                        qualityHintLabel.setText(EditorGlobals.localize("Low (fastest)"));
                        break;
                    case 2:
                        qualityHintLabel.setText(EditorGlobals.localize("Low"));
                        break;
                    case 3:
                        qualityHintLabel.setText(EditorGlobals.localize("Low"));
                        break;
                    case 4:
                        qualityHintLabel.setText(EditorGlobals.localize("Low"));
                        break;
                    case 5:
                        qualityHintLabel.setText(EditorGlobals.localize("Medium"));
                        break;
                    case 6:
                        qualityHintLabel.setText(EditorGlobals.localize("Medium"));
                        break;
                    case 7:
                        qualityHintLabel.setText(EditorGlobals.localize("Medium"));
                        break;
                    case 8:
                        qualityHintLabel.setText(EditorGlobals.localize("High (default)"));
                        break;
                    case 9:
                        qualityHintLabel.setText(EditorGlobals.localize("High"));
                        break;
                    case 10:
                        qualityHintLabel.setText(EditorGlobals.localize("Maximum (slowest)"));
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
        this.matteCheckBox.addListener(this.changeListener);
        this.foreverCheckBox.addListener(this.changeListener);
        this.rebuildOptions();
        this.resetToDefaults();
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.colorsSlider.setValue(256.0f);
        this.colorDitherSlider.setValue(50.0f);
        this.alphaThresholdSlider.setValue(8.0f);
        this.alphaDitherSlider.setValue(40.0f);
        this.transparentCheckBox.setChecked(true);
        this.matteCheckBox.setChecked(false);
        this.qualitySlider.setValue(8.0f);
        this.foreverCheckBox.setChecked(true);
        this.repeatSlider.setValue(1.0f);
    }

    @Override
    public void rebuildOptions() {
        super.rebuildOptions();
        this.add(EditorGlobals.localize("Colors:"));
        this.add(this.colorsSlider).row();
        this.add(EditorGlobals.localize("Color dither:"));
        this.add(this.colorDitherSlider).row();
        this.add(EditorGlobals.localize("Alpha threshold:"));
        this.add(this.alphaThresholdSlider).row();
        this.add(EditorGlobals.localize("Alpha dither:"));
        this.add(this.alphaDitherSlider).row();
        this.add(EditorGlobals.localize("Background:"));
        Table cellTable = EditorGlobals.rowTable(5, this.transparentCheckBox);
        if (this.transparentCheckBox.isChecked()) {
            cellTable.add(this.matteCheckBox).spaceLeft(10.0f);
            if (this.matteCheckBox.isChecked()) {
                cellTable.add(this.backgroundColorButton);
            }
        } else {
            cellTable.add(this.backgroundColorButton);
        }
        this.add(cellTable).row();
        this.add(EditorGlobals.localize("Quality:"));
        this.add(EditorGlobals.rowTable(5, this.qualitySlider, this.qualityHintLabel)).row();
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
            this.add(EditorGlobals.localize("FPS:"));
            this.add(EditorGlobals.rowTable(5, this.fpsSlider, this.qualityHintLabel)).row();
        }
        this.add(EditorGlobals.localize("Playback:"));
        Table table = EditorGlobals.rowTable(5, this.foreverCheckBox);
        if (!this.foreverCheckBox.isChecked()) {
            table.add(this.repeatSlider).growX().minWidth(0.0f);
        } else {
            table.add(this.includeLastFrameCheckBox);
        }
        this.add(table).row();
        this.exportDialog.resizeToFit();
        this.restoreFocus();
        this.updatingUi = true;
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportGif settings = new ExportGif();
        this.fillExportImage(settings);
        settings.colors = (int)this.colorsSlider.value;
        settings.colorDither = this.colorDitherSlider.value;
        settings.alphaThreshold = (int)this.alphaThresholdSlider.value;
        settings.alphaDither = this.alphaDitherSlider.value;
        settings.transparency = this.transparentCheckBox.isChecked();
        settings.background = !settings.transparency || this.matteCheckBox.isChecked() ? new Color(this.backgroundColor) : null;
        settings.quality = (int)this.qualitySlider.value;
        settings.repeat = this.foreverCheckBox.isChecked() || settings.isCurrentExport() ? 0 : (int)this.repeatSlider.value;
        return settings;
    }

    @Override
    public void applyExportSettings(ExportSettings exportSettings) {
        ExportGif exportGif = (ExportGif)exportSettings;
        ExportGifPanel panel = this;
        super.loadExportImage(exportGif);
        panel.colorsSlider.setValue(exportGif.colors);
        panel.colorDitherSlider.setValue(exportGif.colorDither);
        panel.alphaThresholdSlider.setValue(exportGif.alphaThreshold);
        panel.alphaDitherSlider.setValue(exportGif.alphaDither);
        panel.transparentCheckBox.setChecked(exportGif.transparency);
        panel.matteCheckBox.setChecked(exportGif.background != null);
        panel.qualitySlider.setValue(exportGif.quality);
        panel.foreverCheckBox.setChecked(exportGif.repeat == 0);
        panel.repeatSlider.setValue(exportGif.repeat);
    }
}

