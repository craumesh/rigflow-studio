package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.BinaryExportOperation;
import com.ownProject.rigflow.editor.export.ExportApng;
import com.ownProject.rigflow.editor.export.ExportAvi;
import com.ownProject.rigflow.editor.export.ExportBinary;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportJpeg;
import com.ownProject.rigflow.editor.export.ExportJson;
import com.ownProject.rigflow.editor.export.ExportMov;
import com.ownProject.rigflow.editor.export.ExportOperation;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.export.ExportPsd;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.export.JsonExportOperation;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import java.util.Locale;

public final class ExportDialog extends EditorDialog {
    private Label versionLabel;
    ButtonGroup<Button> formatButtonGroup;
    private EditorCheckBox jsonRadio;
    private EditorCheckBox binaryRadio;
    private EditorCheckBox gifRadio;
    private EditorCheckBox pngRadio;
    private EditorCheckBox apngRadio;
    private EditorCheckBox psdRadio;
    private EditorCheckBox jpegRadio;
    private EditorCheckBox aviRadio;
    private EditorCheckBox movRadio;
    EditorScrollPane scrollPane;
    public ExportPreviewPanel exportPreviewPanel;
    private Button saveButton;
    private Button loadButton;
    EditorCheckBox openAfterExportCheckBox;
    private JsonExportPanel jsonExportPanel;
    private BinaryExportPanel binaryExportPanel;
    private ExportGifPanel exportGifPanel;
    private ExportJpegPanel exportJpegPanel;
    private ExportPngPanel exportPngPanel;
    private ExportApngPanel exportApngPanel;
    private ExportPsdPanel exportPsdPanel;
    private ExportAviPanel aviExportPanel;
    private ExportMovPanel movExportPanel;
    ExportPanelBase[] exportPanels;
    float minDialogHeight;
    private Action sizeAction;
    private Action moveAction;

    public ExportDialog() {
        super(EditorGlobals.localize("Export"));
        this.versionLabel = "1.0.0".equals("99.99.99") ? new Label("", EditorGlobals.skin, "default", new Color(0x8F8F8FFF)) : new Label("Rigflow 1.0.0", EditorGlobals.skin, "default", new Color(0x8F8F8FFF));
        this.exportPreviewPanel = new ExportPreviewPanel(this);
        this.jsonRadio = new EditorCheckBox("JSON", "radio");
        this.jsonRadio.setChecked(true);
        this.binaryRadio = new EditorCheckBox(EditorGlobals.localize("Binary"), "radio");
        this.gifRadio = new EditorCheckBox("GIF", "radio");
        this.pngRadio = new EditorCheckBox("PNG", "radio");
        this.apngRadio = new EditorCheckBox("APNG", "radio");
        this.psdRadio = new EditorCheckBox("PSD", "radio");
        this.jpegRadio = new EditorCheckBox("JPEG", "radio");
        this.aviRadio = new EditorCheckBox("AVI", "radio");
        this.movRadio = new EditorCheckBox("MOV", "radio");
        this.formatButtonGroup = new EditorButtonGroup<>(this.jsonRadio, this.binaryRadio, this.gifRadio, this.pngRadio, this.apngRadio, this.psdRadio, this.jpegRadio, this.aviRadio, this.movRadio);
        ButtonGroup<Button> buttonGroup = this.formatButtonGroup;
        for (Button formatButton : buttonGroup.getButtons()) {
            ((TextButton)formatButton).getLabelCell().fillX().expandX();
        }
        this.scrollPane = new EditorScrollPane(null) {
            @Override
            public void act(float delta) {
                super.act(delta);
                this.setScrollingDisabled(true, ExportDialog.this.hasActions());
            }

            @Override
            public void layout() {
                super.layout();
                float requiredPad = this.getScrollBarWidth() + 10.0f;
                ExportPanelBase exportPanelBase = getSelectedPanel();
                if (exportPanelBase.getPadRight() != requiredPad) {
                    exportPanelBase.padRight(requiredPad);
                    exportPanelBase.invalidateHierarchy();
                    ExportDialog.this.setWidth(ExportDialog.this.getPrefWidth());
                    keepWithinStage();
                }
            }
        };
        this.scrollPane.useDarkFades();
        this.saveButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Save"), "save");
        this.loadButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Load"), "load");
        this.openAfterExportCheckBox = new EditorCheckBox(EditorGlobals.localize("Open after export"));
        ExportPanelBase[] panels = new ExportPanelBase[9];
        ExportDialog jsonPanelOwner = this;
        this.jsonExportPanel = new JsonExportPanel(jsonPanelOwner, jsonPanelOwner.jsonRadio);
        panels[0] = this.jsonExportPanel;
        ExportDialog binaryPanelOwner = this;
        this.binaryExportPanel = new BinaryExportPanel(binaryPanelOwner, binaryPanelOwner.binaryRadio);
        panels[1] = this.binaryExportPanel;
        ExportDialog gifPanelOwner = this;
        this.exportGifPanel = new ExportGifPanel(gifPanelOwner, gifPanelOwner.gifRadio);
        panels[2] = this.exportGifPanel;
        ExportDialog pngPanelOwner = this;
        this.exportPngPanel = new ExportPngPanel(pngPanelOwner, pngPanelOwner.pngRadio);
        panels[3] = this.exportPngPanel;
        ExportDialog apngPanelOwner = this;
        this.exportApngPanel = new ExportApngPanel(apngPanelOwner, apngPanelOwner.apngRadio);
        panels[4] = this.exportApngPanel;
        ExportDialog psdPanelOwner = this;
        this.exportPsdPanel = new ExportPsdPanel(psdPanelOwner, psdPanelOwner.psdRadio);
        panels[5] = this.exportPsdPanel;
        ExportDialog jpegPanelOwner = this;
        this.exportJpegPanel = new ExportJpegPanel(jpegPanelOwner, jpegPanelOwner.jpegRadio);
        panels[6] = this.exportJpegPanel;
        ExportDialog aviPanelOwner = this;
        this.aviExportPanel = new ExportAviPanel(aviPanelOwner, aviPanelOwner.aviRadio);
        panels[7] = this.aviExportPanel;
        ExportDialog movPanelOwner = this;
        this.movExportPanel = new ExportMovPanel(movPanelOwner, movPanelOwner.movRadio);
        panels[8] = this.movExportPanel;
        this.exportPanels = panels;
        new EditorTooltip(this.saveButton, EditorGlobals.localizeTooltip("Save the export settings in a JSON file for use with command line export"));
        new EditorTooltip(this.loadButton, EditorGlobals.localizeTooltip("Load previously saved export settings from a JSON file"));
        new EditorTooltip(this.openAfterExportCheckBox, EditorGlobals.localizeTooltip("The exported file or folder will be opened after export"));
        Table formatTable = new Table(EditorGlobals.skin).padBottom(3.0f);
        formatTable.defaults().left().fillX().height(EditorGlobals.buttonHeight);
        formatTable.add(EditorGlobals.localize("Data"), "default", EditorUi.headerColor).padLeft(2.0f).padBottom(1.0f).row();
        formatTable.add(this.jsonRadio).row();
        formatTable.add(this.binaryRadio).row();
        formatTable.add(EditorGlobals.localize("Image"), "default", EditorUi.headerColor).padLeft(2.0f).padBottom(1.0f).padTop(4.0f).row();
        formatTable.add(this.gifRadio).row();
        formatTable.add(this.pngRadio).row();
        formatTable.add(this.apngRadio).row();
        formatTable.add(this.psdRadio).row();
        formatTable.add(this.jpegRadio).row();
        formatTable.add(EditorGlobals.localize("Video"), "default", EditorUi.headerColor).padLeft(2.0f).padBottom(1.0f).padTop(4.0f).row();
        formatTable.add(this.aviRadio).row();
        formatTable.add(this.movRadio);
        Table contentTable = this.getContentTable().padRight(0.0f).padBottom(0.0f);
        contentTable.padTop(1.0f).left().defaults().space(5.0f);
        contentTable.add(formatTable).top();
        contentTable.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).pad(9.0f, 4.0f, 7.0f, 4.0f).width(1.0f).fillY();
        contentTable.add(this.scrollPane).grow().minSize(0.0f);
        Table fileButtonTable = EditorGlobals.rowTable(6);
        fileButtonTable.add(this.saveButton).uniform().fill();
        fileButtonTable.add(this.loadButton).uniform().fill();
        this.getButtonTable().add(fileButtonTable).uniform(false, false);
        this.getButtonTable().add(this.openAfterExportCheckBox).expandX().right().uniform(false, false).fill(false).padRight(12.0f).padLeft(12.0f);
        Button exportButton = (Button)EditorGlobals.createImageTextButton(EditorGlobals.localize("Export"), "export");
        this.button(exportButton, Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        Cell cell = (Cell)this.getCell(contentTable);
        cell.minHeight(0.0f);
        contentTable.invalidateHierarchy();
        this.minDialogHeight = this.getPrefHeight();
        cell.minHeight(Value.minHeight);
        contentTable.invalidateHierarchy();
        EventListener formatListener = new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!((CheckBox)actor).isChecked()) {
                    return;
                }
                ButtonGroup<Button> buttonGroup = formatButtonGroup;
                selectPanel(exportPanels[buttonGroup.getButtons().indexOf((Button)actor, true)]);
            }
        };
        this.jsonRadio.addListener(formatListener);
        this.binaryRadio.addListener(formatListener);
        this.apngRadio.addListener(formatListener);
        this.gifRadio.addListener(formatListener);
        this.psdRadio.addListener(formatListener);
        this.jpegRadio.addListener(formatListener);
        this.pngRadio.addListener(formatListener);
        this.aviRadio.addListener(formatListener);
        this.movRadio.addListener(formatListener);
        this.scrollPane.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (inputEvent.getTarget() != scrollPane) {
                    scrollPane.cancel();
                }
                return true;
            }
        });
        this.saveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ExportDialog dialog = ExportDialog.this;
                new SaveExportSettingsDialog(dialog, EditorGlobals.localize("Save Export Settings"), null, "Export Settings", new String[]{"json"}, RecentPathType.exportSettings, null, false, false, null, false);
            }
        });
        this.loadButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ExportDialog dialog = ExportDialog.this;
                new LoadExportSettingsDialog(dialog, EditorGlobals.localize("Load Export Settings"), null, "Export Settings", new String[]{"json"}, RecentPathType.exportSettings, null, false, true, null, false);
            }
        });
    }

    private boolean loadLastExportSettings() {
        String[] typeNames = new String[]{"json", "binary", "gif", "png", "apng", "psd", "jpeg", "avi", "mov"};
        int typeCount = typeNames.length;
        for (int j = 0; j < typeCount; ++j) {
            String typeName = typeNames[j];
            ExportSettings exportSettings = (ExportSettings)EditorGlobals.editor.project.savedExportSettings.get(typeName);
            if (exportSettings == null) {
                exportSettings = (ExportSettings)EditorGlobals.prefs.export.get(typeName);
            }
            try {
                if (exportSettings == null) continue;
                ExportPanelBase panelForType = this.getPanelForType(typeName);
                panelForType.onPanelShown((ExportPanelBase)null);
                panelForType.applyExportSettings(exportSettings);
            }
            catch (Throwable e) {
                EditorGlobals.logWarning("Unable to load last export settings.", e);
            }
        }
        String lastType = EditorGlobals.editor.project.versionString;
        if (lastType == null) {
            lastType = EditorGlobals.prefs.exportType;
        }
        if (lastType == null) {
            return false;
        }
        ExportSettings lastSettings = (ExportSettings)EditorGlobals.editor.project.savedExportSettings.get(lastType);
        if (lastSettings == null) {
            lastSettings = (ExportSettings)EditorGlobals.prefs.export.get(lastType);
        }
        if (lastSettings == null) {
            return false;
        }
        ExportPanelBase lastPanel;
        try {
            lastPanel = this.getPanelForType(lastType);
        }
        catch (Throwable e) {
            return false;
        }
        this.selectPanel(lastPanel);
        return true;
    }

    public void applyExportSettings(ExportSettings exportSettings) {
        this.selectPanel(this.getPanelForSettings(exportSettings));
        this.getSelectedPanel().applyExportSettings(exportSettings);
    }

    private void saveExportSettings() {
        ExportSettings exportSettings = this.getSelectedPanel().buildExportSettings();
        String typeKey = exportSettings.name.toLowerCase(Locale.ROOT);
        EditorGlobals.prefs.exportType = typeKey;
        EditorGlobals.prefs.export.put(typeKey, exportSettings);
        EditorGlobals.prefs.save();
        EditorGlobals.editor.project.versionString = exportSettings.toString();
        EditorGlobals.editor.project.savedExportSettings.put(typeKey, exportSettings);
    }

    public ExportPanelBase getSelectedPanel() {
        return (ExportPanelBase)this.scrollPane.getActor();
    }

    public void selectPanel(ExportPanelBase panel) {
        ExportPanelBase previousPanel = this.getSelectedPanel();
        if (previousPanel != null) {
            previousPanel.onPanelHidden(panel);
        }
        panel.onPanelShown(previousPanel);
        panel.checkBox.setChecked(true);
        this.scrollPane.setActor(panel);
        this.resizeToFit();
    }

    private ExportPanelBase getPanelForSettings(ExportSettings exportSettings) {
        if (exportSettings instanceof ExportJson) {
            return this.jsonExportPanel;
        }
        if (exportSettings instanceof ExportBinary) {
            return this.binaryExportPanel;
        }
        if (exportSettings instanceof ExportGif) {
            return this.exportGifPanel;
        }
        if (exportSettings instanceof ExportPng) {
            return this.exportPngPanel;
        }
        if (exportSettings instanceof ExportApng) {
            return this.exportApngPanel;
        }
        if (exportSettings instanceof ExportPsd) {
            return this.exportPsdPanel;
        }
        if (exportSettings instanceof ExportJpeg) {
            return this.exportJpegPanel;
        }
        if (exportSettings instanceof ExportAvi) {
            return this.aviExportPanel;
        }
        if (exportSettings instanceof ExportMov) {
            return this.movExportPanel;
        }
        throw new RuntimeException();
    }

    private ExportPanelBase getPanelForType(String typeName) {
        if (typeName.equals("json")) {
            return this.jsonExportPanel;
        }
        if (typeName.equals("binary")) {
            return this.binaryExportPanel;
        }
        if (typeName.equals("gif")) {
            return this.exportGifPanel;
        }
        if (typeName.equals("png")) {
            return this.exportPngPanel;
        }
        if (typeName.equals("apng")) {
            return this.exportApngPanel;
        }
        if (typeName.equals("psd")) {
            return this.exportPsdPanel;
        }
        if (typeName.equals("jpeg")) {
            return this.exportJpegPanel;
        }
        if (typeName.equals("avi")) {
            return this.aviExportPanel;
        }
        if (typeName.equals("mov")) {
            return this.movExportPanel;
        }
        throw new RuntimeException("Unknown export settings type: " + typeName);
    }

    public void resizeToFit() {
        this.scrollPane.act(0.0f);
        this.scrollPane.invalidateHierarchy();
        float width = this.getWidth();
        float height = this.getHeight();
        float targetWidth = width >= this.getPrefWidth() ? width : this.getPrefWidth();
        float targetHeight = height >= this.getPrefHeight() ? height : this.getPrefHeight();
        if (width >= targetWidth && height >= targetHeight) {
            return;
        }
        this.removeAction(this.sizeAction);
        this.removeAction(this.moveAction);
        this.sizeAction = Actions.sizeTo(targetWidth, targetHeight, EditorGlobals.advancedPrefs.animations ? 0.6f : 0.25f, Interpolation.pow2Out);
        this.addAction(this.sizeAction);
        this.moveAction = Actions.moveTo(this.getX(), this.getY() + (height - targetHeight), EditorGlobals.advancedPrefs.animations ? 0.6f : 0.25f, Interpolation.pow2Out);
        this.addAction(this.moveAction);
    }

    @Override
    public float getPrefHeight() {
        float prefHeight = Math.min(super.getPrefHeight(), EditorGlobals.stage.getHeight());
        return Math.max(prefHeight, this.minDialogHeight);
    }

    @Override
    public float getMinHeight() {
        return this.minDialogHeight;
    }

    @Override
    public Dialog show(Stage stage, Action action) {
        Array<SkeletonModel> skeletons = EditorGlobals.editor.project.getExportSkeletons();
        if (skeletons.isEmpty()) {
            EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Unable to export"), EditorGlobals.localize("This project does not contain skeletons that can be exported."));
            return this;
        }
        boolean hasExportableAnimation = false;
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = skeletons.get(j);
            int animationCount = skeletonModel.animations.size;
            for (int k = 0; k < animationCount; ++k) {
                AnimationModel animation = skeletonModel.animations.get(k);
                if (animation.exportEnabled) {
                    hasExportableAnimation = true;
                    break;
                }
            }
        }
        if (!hasExportableAnimation) {
            EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Unable to export"), EditorGlobals.localize("No skeletons contain animations that can be exported."));
            return this;
        }
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.setChecked(false);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
        if (!this.loadLastExportSettings()) {
            if (this.scrollPane.getActor() == null) {
                this.selectPanel(this.jsonExportPanel);
            } else {
                this.getSelectedPanel().onPanelShown((ExportPanelBase)null);
            }
        }
        if ("1.0.0".contains("+")) {
            EditorGlobals.editor.project.skeletons.first().animations = null;
        }
        return super.show(stage, action);
    }

    @Override
    public void hide(Action action) {
        super.hide(action);
        this.exportPreviewPanel.setVisible(false);
        this.getSelectedPanel().onPanelHidden((ExportPanelBase)null);
    }

    @Override
    public void toFront() {
        super.toFront();
        this.exportPreviewPanel.setZIndex(this.getZIndex() + 1);
    }

    @Override
    public boolean containsActor(Actor actor) {
        return super.containsActor(actor) || actor.isDescendantOf(this.exportPreviewPanel);
    }

    @Override
    public void onResult(Object result) {
        if (!EditorGlobals.editor.headlessFlag) {
            this.saveExportSettings();
        }
        if (!((Boolean)result)) {
            return;
        }
        ExportPanelBase panel = this.getSelectedPanel();
        if (!panel.validateSettings()) {
            if (EditorGlobals.editor.headlessFlag) {
                throw new RuntimeException("Invalid export settings.");
            }
            return;
        }
        ExportSettings exportSettings = panel.buildExportSettings();
        ExportOperation exportOperation = null;
        try {
            if (exportSettings instanceof ExportJson) {
                exportOperation = new JsonExportOperation((ExportJson)exportSettings);
            } else if (exportSettings instanceof ExportBinary) {
                exportOperation = new BinaryExportOperation((ExportBinary)exportSettings);
            } else if (exportSettings instanceof ExportImage) {
                exportOperation = new ImageExportOperation((ExportImage)exportSettings, false, 0);
            }
            if (exportOperation == null) {
                throw new RuntimeException();
            }
        }
        catch (Throwable e) {
            EditorGlobals.logError("Unable to prepare export:", e);
            EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error exporting"), EditorGlobals.localize("An error occurred while exporting.") + "\n\n" + EditorGlobals.localize("Please see the log file for details."));
            return;
        }
        ExportOperation operation = exportOperation;
        ExportProgressDialog exportProgressDialog = new ExportProgressDialog(EditorGlobals.localize("Exporting..."), operation);
        ExportProgressDialog progressDialog = exportProgressDialog;
        exportProgressDialog.show(EditorGlobals.stage);
        new Thread(new RunExportTask(this, operation, exportSettings, progressDialog), "Export").start();
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        super.draw(gdxBatch, parentAlpha);
        this.versionLabel.getColor().a = this.getColor().a;
        this.versionLabel.setPosition(this.getWidth() - this.versionLabel.getWidth() - 20.0f, this.getHeight() - 35.0f);
        this.versionLabel.moveBy(this.getX(), this.getY());
        this.versionLabel.draw(gdxBatch, parentAlpha);
        this.versionLabel.moveBy(-this.getX(), -this.getY());
    }
}

