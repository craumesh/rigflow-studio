package com.ownProject.rigflow.editor.ui.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.AdvancedPrefs;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.Prefs;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.InstanceLockManager;
import com.ownProject.rigflow.editor.dopesheet.Dopesheet;
import com.ownProject.rigflow.editor.i18n.FontMetricsCache;
import com.ownProject.rigflow.editor.i18n.Localization;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.dialog.OpenCreditsListener;
import com.ownProject.rigflow.editor.ui.menu.PopupScrollPane;
import com.ownProject.rigflow.editor.ui.theme.UiFactory;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.IconListWidget;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import java.lang.reflect.Field;
import java.util.Locale;

public final class SettingsDialog extends EditorDialog {
    static final InputListener resetClickListener;
    static final Array<SettingsEntry> allEntries;
    public static SettingsDialog settingsDialog;
    private static BackgroundSettingsEntry backgroundSettingsEntry;
    private static SettingsEntry boneScaleEntry;
    private static SettingsEntry dopesheetItemHeightEntry;
    private static SettingsEntry msaaEntry;
    private static SettingsEntry linearFilteringEntry;
    private static SettingsEntry pixelGridEntry;
    private static SettingsEntry toolbarPositionEntry;
    private static SettingsEntry toolbarTextEntry;
    private static AdvancedPrefs defaultPrefs;
    private AdvancedPrefs originalPrefs;
    private float flashTimer;
    private List<SettingsSection> sectionsList;
    private Table entriesTable;
    EditorScrollPane scrollPane;
    private Drawable separatorDrawable;
    IconListWidget languageSelect;
    SelectBox<String> fontTypeSelectBox;
    SelectBox<String> fontSizeSelectBox;

    public SettingsDialog() {
        super(EditorGlobals.localize("Rigflow Settings"));
        this.setResizable(true);
        UiTheme theme = UiTheme.current();
        this.separatorDrawable = EditorGlobals.skin.newDrawable("white", theme.borderDefault);
        ImageTextButton defaultsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Defaults"), "defaults", UiStyleNames.BTN_GHOST);
        ImageTextButton creditsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Credits"), "credits", UiStyleNames.BTN_GHOST);
        this.entriesTable = new Table(EditorGlobals.skin).top().padBottom(8.0f);
        this.entriesTable.columnDefaults(0).fill().expandX();
        this.entriesTable.columnDefaults(1).fill().padRight(10.0f);
        this.scrollPane = new EditorScrollPane(this.entriesTable);
        this.scrollPane.useDarkFades();
        this.sectionsList = new List(EditorGlobals.skin) {
            @Override
            public String toString(Object item) {
                return ((SettingsSection)item).itemName;
            }
        };
        this.sectionsList.setTypeToSelect(true);
        this.sectionsList.setItems(SettingsSection.values());
        this.sectionsList.getItems().removeValue(SettingsSection.Version, true);
        ListStyle listStyle = new ListStyle(this.sectionsList.getStyle());
        listStyle.background = EditorGlobals.skin.newDrawable("white", theme.bgModalFooter);
        listStyle.background.setTopHeight(8.0f);
        listStyle.background.setBottomHeight(8.0f);
        listStyle.background.setLeftWidth(6.0f);
        listStyle.background.setRightWidth(6.0f);
        listStyle.selection = EditorGlobals.skin.newDrawable(UiStyleNames.BG_NAV_ACTIVE);
        listStyle.selection.setLeftWidth(12.0f);
        listStyle.selection.setRightWidth(12.0f);
        listStyle.selection.setTopHeight(6.0f);
        listStyle.selection.setBottomHeight(6.0f);
        listStyle.over = EditorGlobals.skin.newDrawable("over-round");
        listStyle.over.setLeftWidth(12.0f);
        listStyle.over.setRightWidth(12.0f);
        listStyle.over.setTopHeight(6.0f);
        listStyle.over.setBottomHeight(6.0f);
        listStyle.fontColorUnselected = theme.textSecondary;
        listStyle.fontColorSelected = Color.WHITE;
        this.sectionsList.setStyle(listStyle);
        this.sectionsList.setSelected(SettingsSection.Application);
        this.rebuildEntries();
        this.getButtonTable().defaults().uniform(false, false);
        this.getButtonTable().add(creditsButton);
        this.getButtonTable().add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).width(1.0f).height(18.0f);
        this.getButtonTable().add(defaultsButton);
        this.getButtonTable().add().expandX().minWidth(0.0f);
        Actor saveButton = (Actor)EditorGlobals.createImageTextButton(EditorGlobals.localize("Save"), "save", UiStyleNames.BTN_PRIMARY);
        this.getButtonTable().add(saveButton).uniform();
        this.setObject(saveButton, Boolean.TRUE);
        this.getContentTable().pad(0.0f);
        this.getContentTable().add(this.sectionsList).fillY().width(EditorGlobals.scaleCeil(148.0f));
        this.getContentTable().add(UiFactory.hairlineVertical()).width(1.0f).fillY();
        this.getContentTable().add(this.scrollPane).grow().minHeight(100.0f).padLeft(8.0f);
        this.getCell(this.getContentTable()).space(0.0f);
        this.getCell(this.getButtonTable()).space(0.0f);
        this.sectionsList.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                scrollPane.setScrollY(0.0f);
                scrollPane.updateVisualScroll();
                rebuildEntries();
            }
        });
        defaultsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                new EditorDialog(EditorGlobals.localize("Reset to Defaults")) {
                    @Override
                    public void onResult(Object result) {
                        if (!((Boolean)result)) {
                            return;
                        }
                        EditorGlobals.advancedPrefs = EditorGlobals.prefs.advanced = new AdvancedPrefs();
                        EditorGlobals.prefs.advanced.resetDefaults();
                        SettingsDialog.this.rebuildEntries();
                        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
                        EditorGlobals.ui.updateToolbar();
                    }
                }.text(EditorGlobals.localize("Are you sure you want to reset all settings to the defaults?")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE).show(EditorGlobals.stage);
            }
        });
        creditsButton.addListener(new OpenCreditsListener());
        defaultsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel");
        this.button(defaultsButton, Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getButtonTable().getCell(defaultsButton).uniform();
        this.rebuildEntries();
    }

    @Override
    public Dialog show(Stage stage, Action action) {
        synchronized (Prefs.lock) {
            this.originalPrefs = Prefs.json.fromJson(AdvancedPrefs.class, Prefs.json.toJson(EditorGlobals.advancedPrefs));
        }
        this.rebuildEntries();
        return super.show(stage, action);
    }

    public void rebuildEntries() {
        float savedScrollY = this.scrollPane.getScrollY();
        SettingsSection settingsSection = this.sectionsList.getSelection().first();
        this.entriesTable.clearChildren();
        if (settingsSection == SettingsSection.Application) {
            this.addSectionEntries(SettingsSection.Version);
        }
        this.addSectionEntries(settingsSection);
        this.scrollPane.invalidate();
        this.scrollPane.validate();
        this.scrollPane.validate();
        this.scrollPane.setScrollY(savedScrollY);
        this.scrollPane.updateVisualScroll();
    }

    private void addSectionEntries(SettingsSection section) {
        this.entriesTable.add(section.itemName, "default", UiTheme.current().textPrimary).left().colspan(2).pad(10.0f, 8.0f, 6.0f, 10.0f);
        this.entriesTable.row();
        this.entriesTable.add(new ImageWidget(this.separatorDrawable)).pad(0.0f, 8.0f, 2.0f, 10.0f).height(1.0f).fillX().colspan(2).row();
        boolean first = true;
        for (SettingsEntry entry : allEntries) {
            if (entry.settingsSection != section) continue;
            if (!first) {
                this.entriesTable.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable(UiStyleNames.BG_DIVIDER))).pad(0.0f, 8.0f, 0.0f, 10.0f).height(1.0f).fillX().colspan(2).row();
            }
            first = false;
            this.addEntryRow(entry);
        }
    }

    private void addEntryRow(SettingsEntry entry) {
        Label label = new Label(entry.displayName, EditorGlobals.skin);
        Class<?> fieldType = null;
        Object currentValue;
        Field field;
        if (entry.prefFieldName == null || entry.settingsSection == SettingsSection.Files) {
            currentValue = null;
            field = null;
        } else {
            try {
                field = AdvancedPrefs.class.getField(entry.prefFieldName);
                currentValue = field.get(EditorGlobals.advancedPrefs);
                fieldType = field.getType();
            }
            catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
        if (entry.prefFieldNames != null && entry.settingsSection != SettingsSection.Files) {
            this.updateModifiedMarker(label, entry.prefFieldNames);
        }
        String tooltip = entry.tooltipText;
        if (tooltip.contains("%1")) {
            tooltip = tooltip.replace("%1", EditorGlobals.editor.hotkeyManager.getShortcut("Instant Tooltips"));
        }
        Label tooltipLabel = new Label(tooltip, EditorGlobals.skin);
        tooltipLabel.setWrap(true);
        LabelStyle tooltipStyle = new LabelStyle(tooltipLabel.getStyle());
        tooltipStyle.fontColor = EditorGlobals.skin.getColor("gray");
        tooltipLabel.setStyle(tooltipStyle);
        SpriteDrawable rowBackground = (SpriteDrawable)EditorGlobals.skin.newDrawable("white", Color.CLEAR);
        Table table = new Table(EditorGlobals.skin).background(rowBackground).top();
        table.add(label).pad(6.0f, 8.0f, 1.0f, 8.0f).left().row();
        table.add(tooltipLabel).pad(1.0f, 8.0f, 7.0f, 8.0f).fillX().expandX();
        Container<Actor> newContainer = new Container<>();
        newContainer.setBackground(rowBackground);
        Container<Actor> valueContainer = newContainer.padRight(4.0f).left();
        this.entriesTable.add(table);
        this.entriesTable.add(valueContainer).row();
        SettingsRowHoverListener hoverListener = new SettingsRowHoverListener(rowBackground);
        table.addListener(hoverListener);
        valueContainer.addListener(hoverListener);
        table.setTouchable(Touchable.enabled);
        valueContainer.setTouchable(Touchable.enabled);
        Actor customActor = entry.createActor(this);
        if (customActor != null) {
            if (entry.prefFieldName != null) {
                customActor.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent changeEvent, Actor actor) {
                        updateModifiedMarker(label, entry.prefFieldNames);
                    }
                });
            }
            valueContainer.setActor(customActor);
        } else if (fieldType == Boolean.TYPE) {
            EditorCheckBox editorCheckBox = new EditorCheckBox("", UiStyleNames.CHECK_SWITCH);
            editorCheckBox.setChecked((Boolean)currentValue);
            editorCheckBox.addListener(resetClickListener);
            editorCheckBox.addListener(new SettingsCheckBoxListener(this, field, editorCheckBox, label, entry));
            ToggleClickListener toggleListener = new ToggleClickListener(editorCheckBox);
            table.addListener(toggleListener);
            valueContainer.addListener(toggleListener);
            valueContainer.setActor(editorCheckBox);
        } else if (fieldType == Integer.TYPE) {
            NumericSlider numericSlider = new NumericSlider(entry.prefFieldName.toLowerCase(Locale.ROOT), entry.sliderMin, entry.sliderMax, entry.sliderStep);
            numericSlider.isIntegerOnly = true;
            if (entry.inputMin != -1.0f) {
                numericSlider.minValue = entry.inputMin;
                numericSlider.clampToSliderMax = false;
            }
            if (entry.inputMax != -1.0f) {
                numericSlider.maxValue = entry.inputMax;
                numericSlider.clampToSliderMin = false;
            }
            numericSlider.setValue((Integer)currentValue);
            numericSlider.addListener(resetClickListener);
            numericSlider.addListener(new SettingsIntSliderListener(this, field, numericSlider, label, entry));
            valueContainer.setActor(numericSlider);
        } else if (fieldType == Float.TYPE) {
            NumericSlider numericSlider = new NumericSlider(entry.prefFieldName.toLowerCase(Locale.ROOT), entry.sliderMin, entry.sliderMax, entry.sliderStep);
            boolean isPercent = entry.prefFieldName.equals("uiScale") || entry.prefFieldName.equals("boneScale");
            float displayScale = isPercent ? 100.0f : 1.0f;
            if (entry.inputMin != -1.0f) {
                numericSlider.minValue = entry.inputMin;
                numericSlider.clampToSliderMax = false;
            }
            if (entry.inputMax != -1.0f) {
                numericSlider.maxValue = entry.inputMax;
                numericSlider.clampToSliderMin = false;
            }
            numericSlider.setValue(((Float)currentValue).floatValue() * displayScale);
            numericSlider.addListener(resetClickListener);
            numericSlider.addListener(new SettingsFloatSliderListener(this, field, numericSlider, displayScale, label, entry));
            valueContainer.setActor(numericSlider);
        } else if (fieldType != null && Enum.class.isAssignableFrom(fieldType)) {
            EditorSelectBox enumSelectBox = new EditorSelectBox(true);
            Array<Object> enumValues = new Array<>();
            Array<String> enumNames = new Array<>();
            for (Object enumConstant : fieldType.getEnumConstants()) {
                enumValues.add(enumConstant);
                enumNames.add(enumConstant.toString());
            }
            enumSelectBox.setItems(enumNames);
            enumSelectBox.setSelectedIndex(enumValues.indexOf(currentValue, false));
            enumSelectBox.addListener(new SettingsEnumSelectListener(this, field, enumValues, enumSelectBox));
            valueContainer.setActor(enumSelectBox);
        } else if (fieldType == Color.class) {
            SettingsColorButton colorButton = new SettingsColorButton(this, entry.displayName, "default", label, entry);
            colorButton.shouldRecordUndo = false;
            colorButton.setColor((Color)currentValue);
            colorButton.addListener(resetClickListener);
            SettingsColorToggleClickListener toggleListener = new SettingsColorToggleClickListener(colorButton);
            table.addListener(toggleListener);
            valueContainer.addListener(toggleListener);
            valueContainer.setActor(colorButton);
        } else if (entry.settingsSection == SettingsSection.Files) {
            SettingsDialogOpenButton openButton = new SettingsDialogOpenButton(entry.prefFieldName.toLowerCase(Locale.ROOT));
            openButton.addListener(resetClickListener);
            SettingsOpenToggleClickListener toggleListener = new SettingsOpenToggleClickListener(openButton);
            table.addListener(toggleListener);
            valueContainer.addListener(toggleListener);
            valueContainer.setActor(openButton);
        } else {
            throw new RuntimeException("Missing actor: " + entry.prefFieldName);
        }
        entry.contentTable = table;
        entry.container = valueContainer;
        entry.label = label;
        entry.controlActor = valueContainer.getActor();
        entry.configureActor(entry.controlActor);
    }

     void setPrefValue(Field field, Object value) {
        try {
            field.set(EditorGlobals.advancedPrefs, value);
        }
        catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }

     void updateModifiedMarker(Label label, String[] fieldNames) {
        try {
            boolean isDefault = true;
            for (String fieldName : fieldNames) {
                Field field = AdvancedPrefs.class.getField(fieldName);
                Object currentValue = field.get(EditorGlobals.advancedPrefs);
                Object defaultValue = field.get(defaultPrefs);
                isDefault = SettingsDialog.objectsEqual(currentValue, defaultValue);
                if (!isDefault) break;
            }
            label.setText((isDefault ? "" : "*") + ("" + label.getText()).replace("*", ""));
        }
        catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }

    private boolean isEntryActive(SettingsEntry entry) {
        if (entry.controlActor == null) {
            return false;
        }
        if (entry.contentTable.isTouchFocusListener()) {
            return true;
        }
        if (entry.container.isTouchFocusListener()) {
            return true;
        }
        if (entry.controlActor.isTouchFocusListener()) {
            return true;
        }
        if (entry.controlActor instanceof EditorCheckBox) {
            return ((EditorCheckBox)entry.controlActor).getClickListener().isVisualPressed();
        }
        if (entry.controlActor instanceof EditorSelectBox) {
            return ((EditorSelectBox)entry.controlActor).getScrollPane().getList().getStage() != null;
        }
        if (entry.controlActor instanceof NumericSlider) {
            return ((NumericSlider)entry.controlActor).slider.isDragging();
        }
        return false;
    }

    @Override
    public void drawStageBackground(Batch batch, float parentAlpha, float drawX, float drawY, float drawWidth, float drawHeight) {
        boolean shouldDraw = true;
        if (this.isEntryActive(linearFilteringEntry)) {
            shouldDraw = false;
        }
        if (this.isEntryActive(pixelGridEntry)) {
            shouldDraw = false;
        }
        if (this.isEntryActive(msaaEntry)) {
            shouldDraw = false;
        }
        if (this.isEntryActive(boneScaleEntry) && EditorGlobals.prefs.showBones) {
            shouldDraw = false;
        }
        if (this.isEntryActive(dopesheetItemHeightEntry) && EditorGlobals.editor.animateMode) {
            shouldDraw = false;
        }
        if (this.isEntryActive(toolbarPositionEntry)) {
            shouldDraw = false;
        }
        if (this.isEntryActive(toolbarTextEntry)) {
            shouldDraw = false;
        }
        if (SettingsDialog.backgroundSettingsEntry.typeSelectBox.getScrollPane().getList().getStage() != null) {
            shouldDraw = false;
        }
        if (SettingsDialog.backgroundSettingsEntry.sizeSlider.slider.isDragging()) {
            shouldDraw = false;
        }
        if (!shouldDraw) {
            this.flashTimer = 2.0f;
        } else if (this.flashTimer > 0.0f) {
            parentAlpha *= Interpolation.fade.apply(0.0f, 1.0f, Math.max(0.0f, 1.0f - this.flashTimer));
            this.flashTimer -= Gdx.graphics.getDeltaTime();
            Gdx.graphics.requestRendering();
        }
        if (shouldDraw) {
            super.drawStageBackground(batch, parentAlpha, drawX, drawY, drawWidth, drawHeight);
        }
    }

    @Override
    public float getPrefWidth() {
        return Math.min(Gdx.graphics.getWidth(), Math.max(super.getPrefWidth() + 20.0f, EditorGlobals.scaleCeil(640.0f)));
    }

    @Override
    public float getPrefHeight() {
        return Math.min(Gdx.graphics.getHeight(), EditorGlobals.ceilScaled(640.0f));
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            EditorGlobals.advancedPrefs = EditorGlobals.prefs.advanced = this.originalPrefs;
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
            return;
        }
        EditorGlobals.prefs.save();
        if (EditorGlobals.advancedPrefs.reuseInstance) {
            InstanceLockManager.acquire(null);
        } else {
            InstanceLockManager.release();
        }
        if (EditorGlobals.advancedPrefs.keyboardType != this.originalPrefs.keyboardType) {
            EditorGlobals.editor.hotkeyManager.addMissingHotkeys();
            EditorGlobals.ui.showToast(EditorGlobals.localize("The hotkeys.txt file has been rewritten."));
        }
        if (EditorGlobals.advancedPrefs.treeIndent != this.originalPrefs.treeIndent) {
            float treeIndent = EditorGlobals.advancedPrefs.treeIndent;
            EditorGlobals.selectionHistory.setIndentSpacing(treeIndent);
            EditorGlobals.selectionHistory.invalidate();
        }
        boolean needsRestart = false;
        if (EditorGlobals.advancedPrefs.keyboardType != this.originalPrefs.keyboardType) {
            needsRestart = true;
        }
        if (EditorGlobals.advancedPrefs.msaa != this.originalPrefs.msaa) {
            needsRestart = true;
        }
        if (!EditorGlobals.advancedPrefs.font.equals(this.originalPrefs.font)) {
            needsRestart = true;
        }
        if (EditorGlobals.advancedPrefs.fontSize != this.originalPrefs.fontSize) {
            needsRestart = true;
        }
        if (EditorGlobals.advancedPrefs.uiScale != this.originalPrefs.uiScale) {
            needsRestart = true;
        }
        if (!EditorGlobals.advancedPrefs.lang.equals(this.originalPrefs.lang)) {
            needsRestart = true;
        }
        if (EditorGlobals.advancedPrefs.uiLinearFiltering != this.originalPrefs.uiLinearFiltering) {
            needsRestart = true;
        }
        if (!EditorGlobals.advancedPrefs.font.equals("Bitmap") && FontMetricsCache.getFontFile(EditorGlobals.advancedPrefs.font) == null) {
            EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Launcher Update"), EditorGlobals.localize("Some of the chosen settings require a launcher update.\nPlease download and reinstall Rigflow."));
        }
        if (needsRestart) {
            EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Settings changed"), EditorGlobals.localize("Some of the chosen settings will not take effect until Rigflow has been restarted."));
        }
    }

    private static boolean objectsEqual(Object first, Object second) {
        return first == second || first != null && first.equals(second);
    }

    static {
        resetClickListener = new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                inputEvent.stop();
                return super.touchDown(inputEvent, x, y, pointer, button);
            }
        };
        allEntries = new Array<>();
        new SettingsEntry(SettingsSection.Files, "rigflow.log", EditorGlobals.localize("Log"), EditorGlobals.localize("Provides details when something goes wrong. This file is overwritten each time Rigflow runs."));
        new SettingsEntry(SettingsSection.Files, "hotkeys.txt", EditorGlobals.localize("Hotkeys"), EditorGlobals.localize("Customize Rigflow's hotkeys by editing this file."));
        new SettingsEntry(SettingsSection.Files, "backup", EditorGlobals.localize("Backups"), EditorGlobals.localize("Contains copies of projects made just before each save and periodically if automatic backup is enabled."));
        dopesheetItemHeightEntry = new SettingsEntry(SettingsSection.Dopesheet, "dopesheetItemHeight", EditorGlobals.localize("Dopesheet item height"), EditorGlobals.localize("The height of each row in the dopesheet."), 15.0f, 28.0f, 1.0f, -1.0f, -1.0f);
        new SettingsEntry(SettingsSection.Application, "uiScale", EditorGlobals.localize("Interface scale"), EditorGlobals.localize("Scales the entire user interface larger or smaller. Scales other than 100% or 200% may appear less sharp."), 100.0f, 200.0f, 1.0f, 50.0f, 400.0f) {
            @Override
            public void configureActor(Actor actor) {
                ((NumericSlider)actor).slider.setSnapToValues(10.0f, new float[]{100.0f, 200.0f});
            }
        };
        new SettingsEntry(SettingsSection.Application, "uiLinearFiltering", EditorGlobals.localize("Interface linear filtering"), EditorGlobals.localize("Scaling of the interface is smoothed using linear filtering. Disabling with 200% interface scale may increase sharpness."));
        new SettingsEntry(SettingsSection.Application, "showWelcome", EditorGlobals.localize("Welcome screen"), EditorGlobals.localize("Show the welcome screen when Rigflow starts."));
        new SettingsEntry(SettingsSection.General, "doubleClick", EditorGlobals.localize("Double click shortcuts"), EditorGlobals.localize("Double clicking can be disabled to avoid accidental triggering on tablets."));
        toolbarPositionEntry = new SettingsEntry(SettingsSection.General, "toolbarPosition", EditorGlobals.localize("Toolbar position"), EditorGlobals.localize("Customize the toolbar position to maximize the usable editor space for your window size."));
        toolbarTextEntry = new SettingsEntry(SettingsSection.General, "toolbarText", EditorGlobals.localize("Toolbar text labels"), EditorGlobals.localize("The text labels can be hidden to take up less space. Automatic hides them when the toolbar no longer fits in the window."));
        new SettingsEntry(SettingsSection.General, "zoomToMouse", EditorGlobals.localize("Zoom to mouse"), EditorGlobals.localize("The mouse wheel zooms to the mouse cursor rather than the center of the screen. Useful when using a touchpad."));
        new SettingsEntry(SettingsSection.Dopesheet, "jumpToKeyFrame", EditorGlobals.localize("Jump to key frame"), EditorGlobals.localize("Set the timeline to the key's frame when a key is selected in the dopesheet."));
        backgroundSettingsEntry = new BackgroundSettingsEntry();
        new SettingsEntry(SettingsSection.General, "autoBackup", EditorGlobals.localize("Automatic backup"), EditorGlobals.localize("The interval in minutes at which the project is saved to the backup folder. Set to zero to disable."), 0.0f, 30.0f, 1.0f, -1.0f, -1.0f);
        new SettingsEntry(SettingsSection.General, "deleteConfirm", EditorGlobals.localize("Delete confirmation"), EditorGlobals.localize("Ask if you are sure before every delete operation."));
        new SettingsEntry(SettingsSection.General, "smoothScrolling", EditorGlobals.localize("Smooth scrolling"), EditorGlobals.localize("Animate scrolling for all scrollbars."));
        new SettingsEntry(SettingsSection.General, "treeIndent", EditorGlobals.localize("Tree indentation"), EditorGlobals.localize("The amount in pixels to indent nodes in the tree view hierarchy."), 10.0f, 20.0f, 1.0f, 10.0f, 20.0f);
        new SettingsEntry(SettingsSection.Graphics, "framerate", EditorGlobals.localize("Editor frame rate"), EditorGlobals.localize("Target editor frame rate for high refresh rate monitors. May be overridden by GPU settings. Does not affect timeline playback frame rate."), 30.0f, 144.0f, 1.0f, 15.0f, 300.0f) {
            @Override
            public void configureActor(Actor actor) {
                ((NumericSlider)actor).slider.setSnapToValues(6.0f, new float[]{60.0f, 120.0f, 144.0f});
            }
        };
        new SettingsEntry(SettingsSection.Graphics, "showFPS", EditorGlobals.localize("Show FPS"), EditorGlobals.localize("Show the framerate in the title bar as frames per second."));
        new SettingsEntry(SettingsSection.Graphics, "backfaceCulling", EditorGlobals.localize("Backface culling"), EditorGlobals.localize("Triangles facing away from the screen are not drawn."));
        new SettingsEntry(SettingsSection.Graphics, "dimSkeletons", EditorGlobals.localize("Dim unselected skeletons"), EditorGlobals.localize("Skeletons not included in the current selection are drawn with transparency."));
        linearFilteringEntry = new SettingsEntry(SettingsSection.Graphics, "linearFiltering", EditorGlobals.localize("Viewport linear filtering"), EditorGlobals.localize("Viewport rendering is smoothed using linear filtering. Disable to use nearest neighbor for pixel art."));
        pixelGridEntry = new SettingsEntry(SettingsSection.Graphics, "pixelGrid", EditorGlobals.localize("Viewport pixel grid"), EditorGlobals.localize("Viewport rendering is rasterized to simulate pixel art. Skeleton rendering is limited to 2048x2048."));
        boneScaleEntry = new SettingsEntry(SettingsSection.Graphics, "boneScale", EditorGlobals.localize("Bone scale"), EditorGlobals.localize("Adjusts the size of the bones and background for very small or very large skeletons."), 0.0f, 300.0f, 0.1f, 0.0f, 800.0f) {
            @Override
            public void configureActor(Actor actor) {
                ((NumericSlider)actor).slider.setSnapToValues(15.0f, new float[]{100.0f, 200.0f, 300.0f});
            }
        };
        new SettingsEntry(SettingsSection.Graphics, "missingImages", EditorGlobals.localize("Missing images"), EditorGlobals.localize("Display \"missing\" placeholder images when an image cannot be loaded."));
        if (!EditorGlobals.isMac) {
            new SettingsEntry(SettingsSection.General, "reuseInstance", EditorGlobals.localize("Reuse instance"), EditorGlobals.localize("Reuse an existing Rigflow instance when opening a Rigflow project file from the filesystem or command line."));
        } else {
            new SettingsEntry(SettingsSection.Application, "keyboardType", EditorGlobals.localize("Keyboard layout"), EditorGlobals.localize("The keyboard layout determines the key names that are written to hotkeys.txt."));
        }
        new SettingsEntry(SettingsSection.General, "tooltips", EditorGlobals.localize("Tooltips"), EditorGlobals.localize("Tooltips are shown for hovered items after a short delay. Tooltips can be shown instantly by pressing %1, even when disabled."));
        new SettingsEntry(SettingsSection.General, "animations", EditorGlobals.localize("Interface animations"), EditorGlobals.localize("Animate various user interface elements."));
        msaaEntry = new SettingsEntry(SettingsSection.Graphics, "msaa", EditorGlobals.localize("Multisample anti-aliasing"), EditorGlobals.localize("Higher quality rendering in Rigflow. GPU support for the chosen setting is required, else it will have no effect.")) {
            @Override
            public Actor createActor(SettingsDialog settingsDialog) {
                EditorSelectBox editorSelectBox = new EditorSelectBox(true);
                editorSelectBox.setItems(EditorGlobals.localize("None"), "2x", "4x", "8x");
                editorSelectBox.setSelected(EditorGlobals.advancedPrefs.msaa + "x");
                editorSelectBox.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent changeEvent, Actor actor) {
                        int[] sampleCounts = new int[]{0, 2, 4, 8};
                        EditorGlobals.advancedPrefs.msaa = sampleCounts[editorSelectBox.getSelectedIndex()];
                    }
                });
                return editorSelectBox;
            }
        };
        new SettingsEntry(SettingsSection.Application, "lang", "*" + EditorGlobals.localize("Language"), EditorGlobals.localize("The user interface language. Some languages cannot be used with the bitmap font.")) {
            @Override
            public Actor createActor(SettingsDialog settingsDialog) {
                settingsDialog.languageSelect = new IconListWidget();
                BitmapFont[] languageFonts = new BitmapFont[]{null, null, null, null, null, null, null, null, null, EditorGlobals.koreanFont, EditorGlobals.chineseSimplifiedFont, EditorGlobals.chineseTraditionalFont, EditorGlobals.japaneseFont};
                if (EditorGlobals.fontName.equals("Chinese Simplified") || EditorGlobals.fontName.equals("Chinese Traditional") || EditorGlobals.fontName.equals("Japanese") || EditorGlobals.fontName.equals("Korean")) {
                    languageFonts[EditorGlobals.languageIds.indexOf(EditorGlobals.fontName, false)] = null;
                }
                IconListWidget languageSelect = settingsDialog.languageSelect;
                languageSelect.fonts = new Array();
                for (BitmapFont font : languageFonts) {
                    languageSelect.fonts.add(font == null ? EditorGlobals.defaultFont : font);
                }
                languageSelect.invalidate();
                languageSelect.popupScrollPane = new PopupScrollPane(languageSelect);
                languageSelect.popupScrollPane.multiSelectList.setItems(languageSelect.items);
                Array<String> nativeNames = EditorGlobals.languageNativeNames;
                if (nativeNames == null) {
                    throw new IllegalArgumentException("newItems cannot be null.");
                }
                float prefWidth = languageSelect.getPrefWidth();
                languageSelect.items.clear();
                languageSelect.items.addAll(nativeNames);
                languageSelect.selection.validate();
                languageSelect.popupScrollPane.multiSelectList.setItems(languageSelect.items);
                languageSelect.invalidate();
                if (prefWidth != languageSelect.getPrefWidth()) {
                    languageSelect.invalidateHierarchy();
                }
                int selectedIndex = EditorGlobals.languageIds.indexOf(EditorGlobals.advancedPrefs.lang, false);
                if (selectedIndex == -1) {
                    selectedIndex = 0;
                }
                if (selectedIndex >= languageSelect.items.size) {
                    selectedIndex = languageSelect.items.size - 1;
                }
                languageSelect.selection.set(languageSelect.items.get(selectedIndex));
                settingsDialog.languageSelect.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent changeEvent, Actor actor) {
                        EditorGlobals.advancedPrefs.lang = EditorGlobals.languageIds.get(settingsDialog.languageSelect.getSelectedIndex());
                        if (EditorGlobals.advancedPrefs.lang.equals("Chinese Simplified")) {
                            settingsDialog.fontTypeSelectBox.setSelected(EditorGlobals.localize("Chinese (Simplified)"));
                        } else if (EditorGlobals.advancedPrefs.lang.equals("Chinese Traditional")) {
                            settingsDialog.fontTypeSelectBox.setSelected(EditorGlobals.localize("Chinese (Traditional)"));
                        } else if (EditorGlobals.advancedPrefs.lang.equals("Japanese")) {
                            settingsDialog.fontTypeSelectBox.setSelected(EditorGlobals.localize("Japanese"));
                        } else if (EditorGlobals.advancedPrefs.lang.equals("Korean")) {
                            settingsDialog.fontTypeSelectBox.setSelected(EditorGlobals.localize("Korean"));
                        } else if (EditorGlobals.advancedPrefs.font.equals("Chinese Simplified") || EditorGlobals.advancedPrefs.font.equals("Chinese Traditional") || EditorGlobals.advancedPrefs.font.equals("Japanese") || EditorGlobals.advancedPrefs.font.equals("Korean")) {
                            if (EditorGlobals.advancedPrefs.fontSize == 13 || EditorGlobals.advancedPrefs.fontSize == 15) {
                                settingsDialog.fontTypeSelectBox.setSelected(EditorGlobals.localize("Bitmap"));
                            } else {
                                settingsDialog.fontTypeSelectBox.setSelected(EditorGlobals.localize("Unicode"));
                            }
                        }
                    }
                });
                return settingsDialog.languageSelect;
            }
        };
        new SettingsEntry(SettingsSection.Application, "font", EditorGlobals.localize("Font"), EditorGlobals.localize("Bitmap renders most efficiently but supports only Latin, Greek, and Cyrillic characters and is only available for medium and large sizes.")) {
            @Override
            public Actor createActor(SettingsDialog settingsDialog) {
                settingsDialog.fontTypeSelectBox = new EditorSelectBox(true);
                Array<String> fontNames = Array.with("Bitmap", "Unicode", "Chinese Simplified", "Chinese Traditional", "Japanese", "Korean");
                settingsDialog.fontTypeSelectBox.setItems(EditorGlobals.localize("Bitmap"), EditorGlobals.localize("Unicode"), EditorGlobals.localize("Chinese (Simplified)"), EditorGlobals.localize("Chinese (Traditional)"), EditorGlobals.localize("Japanese"), EditorGlobals.localize("Korean"));
                settingsDialog.fontTypeSelectBox.setSelectedIndex(fontNames.indexOf(EditorGlobals.advancedPrefs.font, false));
                settingsDialog.fontTypeSelectBox.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent changeEvent, Actor actor) {
                        EditorGlobals.advancedPrefs.font = fontNames.get(settingsDialog.fontTypeSelectBox.getSelectedIndex());
                        if (EditorGlobals.advancedPrefs.font.equals("Bitmap")) {
                            String langValue = settingsDialog.fontSizeSelectBox.getSelection().first();
                            if (!langValue.equals(EditorGlobals.localize("Medium")) && !langValue.equals(EditorGlobals.localize("Large"))) {
                                if (langValue.equals(EditorGlobals.localize("Small"))) {
                                    settingsDialog.fontSizeSelectBox.setSelected(EditorGlobals.localize("Medium"));
                                } else {
                                    settingsDialog.fontSizeSelectBox.setSelected(EditorGlobals.localize("Large"));
                                }
                            }
                        }
                        String text = EditorGlobals.advancedPrefs.lang;
                        if (EditorGlobals.advancedPrefs.font.equals("Chinese Simplified")) {
                            text = "Chinese Simplified";
                        } else if (EditorGlobals.advancedPrefs.font.equals("Chinese Traditional")) {
                            text = "Chinese Traditional";
                        } else if (EditorGlobals.advancedPrefs.font.equals("Japanese")) {
                            text = "Japanese";
                        } else if (EditorGlobals.advancedPrefs.font.equals("Korean")) {
                            text = "Korean";
                        } else if (EditorGlobals.advancedPrefs.lang.equals("Chinese Simplified") || EditorGlobals.advancedPrefs.lang.equals("Chinese Traditional") || EditorGlobals.advancedPrefs.lang.equals("Japanese") || EditorGlobals.advancedPrefs.lang.equals("Korean")) {
                            text = "English";
                        }
                        if (!text.equals(EditorGlobals.advancedPrefs.lang)) {
                            EditorGlobals.advancedPrefs.lang = text;
                            IconListWidget languageSelect = settingsDialog.languageSelect;
                            languageSelect.selection.setProgrammaticChangeEvents(false);
                            String nativeName = Localization.getNativeName(text);
                            if (languageSelect.items.contains(nativeName, false)) {
                                languageSelect.selection.set(nativeName);
                            } else if (languageSelect.items.notEmpty()) {
                                languageSelect.selection.set(languageSelect.items.first());
                            } else {
                                languageSelect.selection.clear();
                            }
                            languageSelect.selection.setProgrammaticChangeEvents(true);
                        }
                    }
                });
                return settingsDialog.fontTypeSelectBox;
            }
        };
        new SettingsEntry(SettingsSection.Application, "fontSize", EditorGlobals.localize("Font size"), EditorGlobals.localize("The user interface font size. The bitmap font is limited to the medium or large sizes.")) {
            @Override
            public Actor createActor(SettingsDialog settingsDialog) {
                settingsDialog.fontSizeSelectBox = new EditorSelectBox(true);
                IntArray fontSizes = IntArray.with(11, 13, 15, 17);
                settingsDialog.fontSizeSelectBox.setItems(EditorGlobals.localize("Small"), EditorGlobals.localize("Medium"), EditorGlobals.localize("Large"), EditorGlobals.localize("Extra Large"));
                int sizeIndex = fontSizes.indexOf(EditorGlobals.advancedPrefs.fontSize);
                if (sizeIndex == -1) {
                    fontSizes.add(EditorGlobals.advancedPrefs.fontSize);
                    SelectBox<String> selectBox = settingsDialog.fontSizeSelectBox;
                    selectBox.getItems().add(EditorGlobals.localize("Custom") + ": " + EditorGlobals.advancedPrefs.fontSize);
                    selectBox = settingsDialog.fontSizeSelectBox;
                    settingsDialog.fontSizeSelectBox.setItems(selectBox.getItems());
                }
                settingsDialog.fontSizeSelectBox.setSelectedIndex(fontSizes.indexOf(EditorGlobals.advancedPrefs.fontSize));
                settingsDialog.fontSizeSelectBox.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent changeEvent, Actor actor) {
                        EditorGlobals.advancedPrefs.fontSize = fontSizes.get(settingsDialog.fontSizeSelectBox.getSelectedIndex());
                        if (EditorGlobals.advancedPrefs.font.equals("Bitmap") && EditorGlobals.advancedPrefs.fontSize != 13 && EditorGlobals.advancedPrefs.fontSize != 15) {
                            settingsDialog.fontTypeSelectBox.setSelected(EditorGlobals.localize("Unicode"));
                        }
                    }
                });
                return settingsDialog.fontSizeSelectBox;
            }
        };
        new VersionSettingsEntry(SettingsSection.Version, null, EditorGlobals.localize("Rigflow version:") + " 1.0.0" + ", " + EditorGlobals.localize("launcher") + ": " + Editor.launcherVersion, EditorGlobals.localize("The running Rigflow and launcher versions."));
        allEntries.sort();
        int backgroundIndex = allEntries.indexOf(backgroundSettingsEntry, true);
        allEntries.removeIndex(backgroundIndex);
        allEntries.insert(backgroundIndex - 1, backgroundSettingsEntry);
        defaultPrefs = new AdvancedPrefs();
    }

    static final class ToggleClickListener extends ClickListener {
        private EditorCheckBox checkBox;

        ToggleClickListener(EditorCheckBox editorCheckBox) {
            this.checkBox = editorCheckBox;
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            this.checkBox.toggle();
            this.checkBox.playToggleAnimation();
            this.checkBox.getClickListener().setVisualPressed(true);
        }
    }

    static final class SettingsCheckBoxListener extends ChangeListener {
        private Field prefField;
        private EditorCheckBox checkBox;
        private Label entryLabel;
        private SettingsEntry settingsEntry;
        private SettingsDialog settingsDialog;

        SettingsCheckBoxListener(SettingsDialog settingsDialog, Field field, EditorCheckBox editorCheckBox, Label label, SettingsEntry settingsEntry) {
            this.settingsDialog = settingsDialog;
            this.prefField = field;
            this.checkBox = editorCheckBox;
            this.entryLabel = label;
            this.settingsEntry = settingsEntry;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            try {
                this.settingsDialog.setPrefValue(this.prefField, this.checkBox.isChecked());
            }
            catch (Throwable e) {
                throw new RuntimeException(e);
            }
            this.settingsDialog.updateModifiedMarker(this.entryLabel, this.settingsEntry.prefFieldNames);
        }
    }

    static final class SettingsColorToggleClickListener extends ClickListener {
        private ColorPreviewButton colorButton;

        SettingsColorToggleClickListener(ColorPreviewButton colorPreviewButton) {
            this.colorButton = colorPreviewButton;
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            this.colorButton.toggle();
            this.colorButton.getClickListener().setVisualPressed(true);
        }
    }

    static final class SettingsEnumSelectListener extends ChangeListener {
        private Field prefField;
        private Array<Object> enumValues;
        private SelectBox<String> selectBox;
        private SettingsDialog settingsDialog;

        SettingsEnumSelectListener(SettingsDialog settingsDialog, Field field, Array<Object> values, SelectBox<String> selectBox) {
            this.settingsDialog = settingsDialog;
            this.prefField = field;
            this.enumValues = values;
            this.selectBox = selectBox;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            try {
                this.settingsDialog.setPrefValue(this.prefField, this.enumValues.get(this.selectBox.getSelectedIndex()));
            }
            catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
    }

    static final class SettingsFloatSliderListener extends ChangeListener {
        private Field prefField;
        private NumericSlider slider;
        private float displayScale;
        private Label entryLabel;
        private SettingsEntry settingsEntry;
        private SettingsDialog settingsDialog;

        SettingsFloatSliderListener(SettingsDialog settingsDialog, Field field, NumericSlider numericSlider, float scale, Label label, SettingsEntry settingsEntry) {
            this.settingsDialog = settingsDialog;
            this.prefField = field;
            this.slider = numericSlider;
            this.displayScale = scale;
            this.entryLabel = label;
            this.settingsEntry = settingsEntry;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            try {
                this.settingsDialog.setPrefValue(this.prefField, this.slider.value / this.displayScale);
            }
            catch (Throwable e) {
                throw new RuntimeException(e);
            }
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
            this.settingsDialog.updateModifiedMarker(this.entryLabel, this.settingsEntry.prefFieldNames);
        }
    }

    static final class SettingsIntSliderListener extends ChangeListener {
        private Field prefField;
        private NumericSlider slider;
        private Label entryLabel;
        private SettingsEntry settingsEntry;
        private SettingsDialog settingsDialog;

        SettingsIntSliderListener(SettingsDialog settingsDialog, Field field, NumericSlider numericSlider, Label label, SettingsEntry settingsEntry) {
            this.settingsDialog = settingsDialog;
            this.prefField = field;
            this.slider = numericSlider;
            this.entryLabel = label;
            this.settingsEntry = settingsEntry;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            try {
                this.settingsDialog.setPrefValue(this.prefField, (int)this.slider.value);
            }
            catch (Throwable e) {
                throw new RuntimeException(e);
            }
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
            this.settingsDialog.updateModifiedMarker(this.entryLabel, this.settingsEntry.prefFieldNames);
        }
    }

    static final class SettingsOpenToggleClickListener extends ClickListener {
        private SettingsDialogOpenButton openButton;

        SettingsOpenToggleClickListener(SettingsDialogOpenButton settingsDialogOpenButton) {
            this.openButton = settingsDialogOpenButton;
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            this.openButton.toggle();
            this.openButton.getClickListener().setVisualPressed(true);
        }
    }

    static final class SettingsRowHoverListener extends InputListener {
        private SpriteDrawable rowBackground;

        SettingsRowHoverListener(SpriteDrawable background) {
            this.rowBackground = background;
        }

        @Override
        public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
            if (pointer != -1) {
                return;
            }
            this.rowBackground.getSprite().setColor(UiTheme.current().hover);
        }

        @Override
        public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
            if (pointer != -1) {
                return;
            }
            this.rowBackground.getSprite().setColor(Color.CLEAR);
        }
    }

    public static final class VersionSettingsEntry extends SettingsEntry {
        VersionSettingsEntry(SettingsSection settingsSection, String prefFieldName, String displayName, String tooltipText) {
            super(settingsSection, prefFieldName, displayName, tooltipText);
        }

        @Override
        public Actor createActor(SettingsDialog settingsDialog) {
            return new Label("", EditorGlobals.skin);
        }
    }
}
