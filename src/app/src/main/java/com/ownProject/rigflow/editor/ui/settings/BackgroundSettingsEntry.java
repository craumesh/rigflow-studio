package com.ownProject.rigflow.editor.ui.settings;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.BackgroundType;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.viewport.BackgroundTypeChangeListener;

public final class BackgroundSettingsEntry extends SettingsEntry {
    public NumericSlider sizeSlider;
    SelectBox<String> typeSelectBox;
    public Cell<ColorPreviewButton> colorButtonCell;
    public Cell sizeSliderCell;
    private Table table;
    private ColorPreviewButton bgColorButton;
    public ColorPreviewButton typeColorButton;
    private ColorPreviewButton gradientColorButton;
    public boolean updating;
    private Array<String> typeLabels = Array.with(EditorGlobals.localize("Checkers"), EditorGlobals.localize("Dots"), EditorGlobals.localize("Lines"), EditorGlobals.localize("Solid"), EditorGlobals.localize("Squares"));
    final Array<BackgroundType> types = Array.with(new BackgroundType[]{BackgroundType.checkers, BackgroundType.dots, BackgroundType.lines, BackgroundType.solid, BackgroundType.squares});

    public BackgroundSettingsEntry() {
        super(SettingsSection.Graphics, null, EditorGlobals.localize("Background"), EditorGlobals.localize("Choose what is drawn in the background."));
        this.prefFieldNames = new String[]{"bgType", "bgColor", "bgTypeColor", "bgGradientColor", "bgSize"};
        this.bgColorButton = new ColorPreviewButton(EditorGlobals.localize("Background color"), "default") {
            @Override
            public void onColorCommitted() {
                if (!updating && SettingsDialog.settingsDialog != null) {
                    SettingsDialog.settingsDialog.rebuildEntries();
                }
            }
        };
        this.bgColorButton.shouldRecordUndo = false;
        this.bgColorButton.isOpaque = true;
        this.bgColorButton.setAlphaEnabled(false);
        this.typeColorButton = new ColorPreviewButton(EditorGlobals.localize("Background color"), "default") {
            @Override
            public void onColorCommitted() {
                if (!updating && SettingsDialog.settingsDialog != null) {
                    SettingsDialog.settingsDialog.rebuildEntries();
                }
            }
        };
        this.typeColorButton.shouldRecordUndo = false;
        this.typeColorButton.isOpaque = true;
        this.gradientColorButton = new ColorPreviewButton(EditorGlobals.localize("Background gradient"), "default") {
            @Override
            public void onColorCommitted() {
                if (!updating && SettingsDialog.settingsDialog != null) {
                    SettingsDialog.settingsDialog.rebuildEntries();
                }
            }
        };
        this.gradientColorButton.shouldRecordUndo = false;
        this.gradientColorButton.isOpaque = true;
        this.sizeSlider = new NumericSlider("bg", 8.0f, 128.0f, 1.0f);
        this.sizeSlider.maxValue = 4096.0f;
        this.sizeSlider.addListener(SettingsDialog.resetClickListener);
        this.sizeSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.advancedPrefs.bgSize = sizeSlider.value;
                if (!updating && SettingsDialog.settingsDialog != null) {
                    SettingsDialog.settingsDialog.rebuildEntries();
                }
            }
        });
        this.typeSelectBox = new EditorSelectBox(true);
        this.typeSelectBox.setItems(this.typeLabels);
        this.typeSelectBox.getScrollPane().getList().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SelectBox<String> selectBox = typeSelectBox;
                EditorGlobals.advancedPrefs.bgType = types.get(selectBox.getScrollPane().getList().getSelectedIndex());
            }
        });
        this.typeSelectBox.addListener(new BackgroundTypeChangeListener(this));
        this.table = new Table().pad(4.0f, 0.0f, 4.0f, 0.0f);
        this.table.addListener(SettingsDialog.resetClickListener);
        this.table.defaults().left();
        this.table.add(this.typeSelectBox).padRight(-7.0f).padBottom(4.0f).colspan(3).row();
        this.table.add(this.bgColorButton).padRight(3.0f);
        this.colorButtonCell = this.table.add(this.typeColorButton).padRight(EditorGlobals.constantValue(3.0f));
        this.table.add(this.gradientColorButton).row();
        Value padTop = EditorGlobals.constantValue(4.0f);
        Cell cell = this.table.add().colspan(3);
        if (padTop == null) {
            throw new IllegalArgumentException("padTop cannot be null.");
        }
        cell.padTop(padTop);
        this.sizeSliderCell = cell;
    }

    @Override
    public Actor createActor(SettingsDialog settingsDialog) {
        this.updating = true;
        this.typeSelectBox.setSelected(this.typeLabels.get(this.types.indexOf(EditorGlobals.advancedPrefs.bgType, false)));
        this.bgColorButton.setColor(EditorGlobals.advancedPrefs.bgColor);
        this.typeColorButton.setColor(EditorGlobals.advancedPrefs.bgTypeColor);
        this.gradientColorButton.setColor(EditorGlobals.advancedPrefs.bgGradientColor);
        this.sizeSlider.setValue(EditorGlobals.advancedPrefs.bgSize);
        this.sizeSliderCell.setActor(EditorGlobals.advancedPrefs.bgType == BackgroundType.solid ? null : this.sizeSlider);
        this.updating = false;
        return this.table;
    }
}

