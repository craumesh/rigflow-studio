package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportAnimation;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportMultiOutput;
import com.ownProject.rigflow.editor.export.ExportOutputType;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.packer.ui.TexturePackerSettingsDialog;
import com.ownProject.rigflow.editor.playback.PlaybackControlsBar;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.filebrowser.FilePathField;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;
import java.io.File;

public abstract class ExportImagePanel extends ExportPanelBase {
    private final String panelTitle;
    private boolean supportsMultiFrameFile;
    private boolean supportsFilePerFrame;
    private boolean isAnimatedFormat;
    private boolean supportsLayers;
    private Array<SkeletonModel> skeletons = new Array<>();
    private Actor focusedActor;
    private int savedCursorPosition;
    protected SelectBox<String> exportTypeSelectBox;
    private ImageTextButton defaultsButton;
    protected ImageTextButton previewButton;
    protected EditorCheckBox togetherRadio;
    protected EditorCheckBox separateRadio;
    protected EditorCheckBox singleSkeletonRadio;
    protected EditorSelectBox<String> skeletonSelectBox;
    protected EditorCheckBox currentRadio;
    protected EditorCheckBox allRadio;
    protected EditorCheckBox singleAnimationRadio;
    private EditorSelectBox<String> animationSelectBox;
    protected EditorCheckBox currentSkinRadio;
    protected EditorCheckBox allSkinsRadio;
    protected EditorCheckBox allNoneRadio;
    protected EditorCheckBox singleSkinRadio;
    private EditorSelectBox<String> skinSelectBox;
    private SelectBox<String> outputTypeSelectBox;
    private EditorCheckBox maximumBoundsCheckBox;
    protected FilePathField fileOutputField;
    protected FilePathField singleFileOutputField;
    protected FilePathField folderOutputField;
    private NumericSlider repeatSlider;
    private NumericSlider pauseSlider;
    protected EditorCheckBox imagesCheckBox;
    protected EditorCheckBox bonesCheckBox;
    protected EditorCheckBox othersCheckBox;
    private EditorCheckBox linearFilteringCheckBox;
    protected ColorPreviewButton backgroundColorButton;
    protected final Color backgroundColor = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    protected NumericSlider fpsSlider;
    protected Label fpsHintLabel;
    public EditorCheckBox includeLastFrameCheckBox;
    public EditorSelectBox<String> sizeModeSelectBox;
    public NumericSlider scaleSlider;
    public NumericTextField fitWidthField;
    public NumericTextField fitHeightField;
    public EditorCheckBox enlargeCheckBox;
    private EditorCheckBox padCheckBox;
    protected EditorCheckBox packCheckBox;
    protected ImageTextButton packSettingsButton;
    private Table rangeRowTable;
    public EditorCheckBox rangeCheckBox;
    public NumericTextField rangeStartField;
    public NumericTextField rangeEndField;
    private Table rangeFieldsTable;
    private Cell rangeFieldsCell;
    private EditorSelectBox<String> msaaSelectBox;
    private Table cropRowTable;
    public EditorCheckBox cropCheckBox;
    private Table cropFieldsTable;
    private Cell cropFieldsCell;
    public NumericTextField cropXField;
    public NumericTextField cropYField;
    public NumericTextField cropWidthField;
    public NumericTextField cropHeightField;
    public PlaybackControlsBar playbackControlsBar;
    protected ChangeListener changeListener;
    public boolean updatingUi;

    public ExportImagePanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox, String title, String fileExtension, boolean supportsMultiFrameFile, boolean isAnimatedFormat, boolean supportsFilePerFrame, boolean supportsLayers) {
        super(exportDialog, editorCheckBox);
        this.panelTitle = title;
        this.supportsMultiFrameFile = supportsMultiFrameFile;
        this.supportsFilePerFrame = supportsFilePerFrame;
        this.isAnimatedFormat = isAnimatedFormat;
        this.supportsLayers = supportsLayers;
        this.exportTypeSelectBox = new EditorSelectBox<>(true);
        this.exportTypeSelectBox.setItems(EditorGlobals.localize("Animation"), EditorGlobals.localize("Current pose"));
        this.togetherRadio = new EditorCheckBox(EditorGlobals.localize("Together"), "radio");
        this.separateRadio = new EditorCheckBox(EditorGlobals.localize("Separate"), "radio");
        this.singleSkeletonRadio = new EditorCheckBox("", "radio");
        new EditorButtonGroup(this.togetherRadio, this.separateRadio, this.singleSkeletonRadio);
        this.skeletonSelectBox = new EditorSelectBox<>(false);
        this.currentRadio = new EditorCheckBox(EditorGlobals.localize("Current"), "radio");
        this.allRadio = new EditorCheckBox(EditorGlobals.localize("All"), "radio");
        this.singleAnimationRadio = new EditorCheckBox("", "radio");
        new EditorButtonGroup(this.currentRadio, this.allRadio, this.singleAnimationRadio);
        this.animationSelectBox = new EditorSelectBox<>(false);
        this.currentSkinRadio = new EditorCheckBox(EditorGlobals.localize("Current"), "radio");
        this.allSkinsRadio = new EditorCheckBox(EditorGlobals.localize("All"), "radio");
        this.allNoneRadio = new EditorCheckBox(EditorGlobals.localize("All + <none>"), "radio");
        this.singleSkinRadio = new EditorCheckBox("", "radio");
        new EditorButtonGroup(this.currentSkinRadio, this.allSkinsRadio, this.allNoneRadio, this.singleSkinRadio);
        this.skinSelectBox = new EditorSelectBox<String>(false) {
            @Override
            public String toString(String skinName) {
                return skinName.isEmpty() ? EditorGlobals.localize("<none>") : skinName;
            }
        };
        this.imagesCheckBox = new EditorCheckBox(EditorGlobals.localize("Images"));
        this.bonesCheckBox = new EditorCheckBox(EditorGlobals.localize("Bones"));
        this.othersCheckBox = new EditorCheckBox(EditorGlobals.localize("Others"));
        this.defaultsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Defaults"), "defaults");
        this.previewButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Preview"), "tabPreview");
        this.outputTypeSelectBox = new EditorSelectBox<>(true);
        this.repeatSlider = new NumericSlider("repeat", 1.0f, 10.0f, 1.0f);
        this.repeatSlider.isIntegerOnly = true;
        this.repeatSlider.maxValue = 65535.0f;
        this.pauseSlider = new NumericSlider("pause", 0.0f, 6.0f, 0.1f);
        this.pauseSlider.decimals = 1;
        this.pauseSlider.slider.setSnapToValues(0.15f, new float[]{1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f});
        this.maximumBoundsCheckBox = new EditorCheckBox(EditorGlobals.localize("Maximum bounds"));
        this.fileOutputField = new ExportImageFilePathField(this, false, fileExtension);
        this.singleFileOutputField = new ExportImageFilePathField(this, false, null);
        this.singleFileOutputField.extraExtensions.add(fileExtension);
        this.folderOutputField = new ExportImageFilePathField(this, true, null);
        this.sizeModeSelectBox = new EditorSelectBox<>(true);
        this.sizeModeSelectBox.setItems(EditorGlobals.localize("Scale"), EditorGlobals.localize("Fit"));
        this.enlargeCheckBox = new EditorCheckBox(EditorGlobals.localize("Enlarge"));
        this.padCheckBox = new EditorCheckBox(EditorGlobals.localize("Pad"));
        this.scaleSlider = new NumericSlider("scale", 1.0f, 200.0f, 0.1f);
        this.scaleSlider.maxValue = Integer.MAX_VALUE;
        this.scaleSlider.decimals = 2;
        this.scaleSlider.slider.setSnapToValues(6.0f, new float[]{25.0f, 50.0f, 75.0f, 100.0f, 125.0f, 150.0f, 175.0f, 200.0f, 300.0f, 400.0f});
        this.fitWidthField = new NumericTextField(1.0f, "");
        this.fitWidthField.isInteger = true;
        this.fitWidthField.minValue = 1.0f;
        this.fitWidthField.fireEnterOnChange = false;
        this.fitWidthField.restoreDefaultOnEnter = false;
        this.fitWidthField.scrollIncrement = 5.0f;
        this.fitWidthField.dragIncrement = 2.0f;
        this.fitHeightField = new NumericTextField(1.0f, "");
        this.fitHeightField.minValue = 1.0f;
        this.fitHeightField.isInteger = true;
        this.fitHeightField.fireEnterOnChange = false;
        this.fitHeightField.restoreDefaultOnEnter = false;
        this.fitHeightField.scrollIncrement = 5.0f;
        this.fitHeightField.dragIncrement = 2.0f;
        this.linearFilteringCheckBox = new EditorCheckBox(EditorGlobals.localize("Linear filtering"));
        this.msaaSelectBox = new EditorSelectBox<>(true);
        this.msaaSelectBox.setItems(EditorGlobals.localize("None"), "2x", "4x", "8x");
        this.msaaSelectBox.setSelected(EditorGlobals.advancedPrefs.msaa + "x");
        this.backgroundColorButton = new ColorPreviewButton(EditorGlobals.localize("Set background color"), "default") {
            @Override
            public void onColorCommitted() {
                ExportImagePanel.this.exportDialog.exportPreviewPanel.requestRefresh();
            }
        };
        this.backgroundColorButton.setAlphaEnabled(false);
        this.backgroundColorButton.setColor(this.backgroundColor);
        this.backgroundColorButton.isDialogModal = true;
        this.fpsSlider = new NumericSlider("fps", 1.0f, 60.0f, 1.0f);
        this.fpsSlider.maxValue = 300.0f;
        this.fpsHintLabel = new Label("", EditorGlobals.skin, "default", Color.LIGHT_GRAY);
        this.includeLastFrameCheckBox = new EditorCheckBox(EditorGlobals.localize("Include last frame"));
        this.packCheckBox = new EditorCheckBox(EditorGlobals.localize("Pack"));
        this.packSettingsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Pack Settings"), "packSettings");
        this.packSettingsButton.setVisible(false);
        this.rangeCheckBox = new EditorCheckBox(EditorGlobals.localize("Range"));
        this.rangeStartField = new NumericTextField(1.0f, "");
        this.rangeEndField = new NumericTextField(1.0f, "");
        this.rangeStartField.isInteger = true;
        this.rangeEndField.isInteger = true;
        this.rangeStartField.minValue = 0.0f;
        this.rangeEndField.minValue = 0.0f;
        this.rangeStartField.fireEnterOnChange = false;
        this.rangeEndField.fireEnterOnChange = false;
        this.rangeFieldsTable = EditorGlobals.rowTable(5, this.rangeCheckBox).padLeft(1.0f).padRight(1.0f);
        this.rangeFieldsTable.add(this.rangeStartField).minWidth(EditorGlobals.scaleCeil(30.0f)).prefWidth(EditorGlobals.scaleCeil(52.0f));
        this.rangeFieldsTable.add(this.rangeEndField).minWidth(EditorGlobals.scaleCeil(30.0f)).prefWidth(EditorGlobals.scaleCeil(52.0f));
        this.rangeRowTable = EditorGlobals.rowTable(0);
        this.rangeRowTable.add(this.rangeCheckBox).height(EditorGlobals.buttonHeight);
        this.rangeFieldsCell = this.rangeRowTable.add().height(EditorGlobals.buttonHeight);
        this.cropCheckBox = new EditorCheckBox(EditorGlobals.localize("Crop"));
        this.cropXField = new NumericTextField(1.0f, "0");
        this.cropYField = new NumericTextField(1.0f, "0");
        this.cropWidthField = new NumericTextField(1.0f, "");
        this.cropHeightField = new NumericTextField(1.0f, "");
        this.cropXField.trimTrailingZero = true;
        this.cropYField.trimTrailingZero = true;
        this.cropXField.decimals = 1;
        this.cropYField.decimals = 1;
        this.cropWidthField.decimals = 1;
        this.cropHeightField.decimals = 1;
        this.cropXField.isInteger = true;
        this.cropYField.isInteger = true;
        this.cropWidthField.isInteger = true;
        this.cropHeightField.isInteger = true;
        this.cropWidthField.minValue = 1.0f;
        this.cropHeightField.minValue = 1.0f;
        this.cropXField.fireEnterOnChange = false;
        this.cropYField.fireEnterOnChange = false;
        this.cropWidthField.fireEnterOnChange = false;
        this.cropHeightField.fireEnterOnChange = false;
        this.cropFieldsTable = EditorGlobals.rowTable(5, this.cropCheckBox).padLeft(1.0f).padRight(1.0f);
        this.cropFieldsTable.add(this.cropXField).minWidth(EditorGlobals.scaleCeil(30.0f)).prefWidth(EditorGlobals.scaleCeil(52.0f));
        this.cropFieldsTable.add(this.cropYField).minWidth(EditorGlobals.scaleCeil(30.0f)).prefWidth(EditorGlobals.scaleCeil(52.0f));
        this.cropFieldsTable.add(this.cropWidthField).minWidth(EditorGlobals.scaleCeil(30.0f)).prefWidth(EditorGlobals.scaleCeil(52.0f));
        this.cropFieldsTable.add("x").padTop(-2.0f);
        this.cropFieldsTable.add(this.cropHeightField).minWidth(EditorGlobals.scaleCeil(30.0f)).prefWidth(EditorGlobals.scaleCeil(52.0f));
        this.cropRowTable = EditorGlobals.rowTable(0);
        this.cropRowTable.add(this.cropCheckBox).height(EditorGlobals.buttonHeight);
        this.cropFieldsCell = this.cropRowTable.add().height(EditorGlobals.buttonHeight);
        this.playbackControlsBar = new PlaybackControlsBar(this.exportDialog.exportPreviewPanel, this);
        new EditorTooltip(this.togetherRadio, EditorGlobals.localizeTooltip("Render all visible skeletons at the same time"));
        new EditorTooltip(this.separateRadio, EditorGlobals.localizeTooltip("Render each visible skeleton separately"));
        new EditorTooltip(this.singleSkeletonRadio, EditorGlobals.localizeTooltip("Render only the selected skeleton"));
        new EditorTooltip(this.repeatSlider, EditorGlobals.localizeTooltip("The number of times to play each animation"));
        new EditorTooltip(this.pauseSlider, EditorGlobals.localizeTooltip("The number of seconds to pause after playing each animation"));
        new EditorTooltip(this.maximumBoundsCheckBox, EditorGlobals.localizeTooltip("Makes all exported frames use the same size"));
        new EditorTooltip(this.msaaSelectBox, EditorGlobals.localizeTooltip("Anti-aliasing for higher quality rendering, especially for the edges of region, mesh, and clipping attachments"));
        new EditorTooltip(this.fpsSlider, EditorGlobals.localizeTooltip("The frames per second for the exported animation"));
        new EditorTooltip(this.includeLastFrameCheckBox, EditorGlobals.localizeTooltip("When unchecked, the last frame of each animation is omitted"));
        new EditorTooltip(this.enlargeCheckBox, EditorGlobals.localizeTooltip("Scales the image up if smaller than the specified size"));
        new EditorTooltip(this.padCheckBox, EditorGlobals.localizeTooltip("Adds blank space to make the output the specified size"));
        new EditorTooltip(this.rangeCheckBox, EditorGlobals.localizeTooltip("Export only the specified frames"));
        new EditorTooltip(this.rangeStartField, EditorGlobals.localizeTooltip("The start frame number"));
        new EditorTooltip(this.rangeEndField, EditorGlobals.localizeTooltip("The end frame number"));
        new EditorTooltip(this.cropXField, EditorGlobals.localizeTooltip("The crop X value in world coordinates"));
        new EditorTooltip(this.cropYField, EditorGlobals.localizeTooltip("The crop Y value in world coordinates"));
        new EditorTooltip(this.cropWidthField, EditorGlobals.localizeTooltip("The crop width in world coordinates"));
        new EditorTooltip(this.cropHeightField, EditorGlobals.localizeTooltip("The crop height in world coordinates"));
        this.skeletonSelectBox.getScrollPane().getList().addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                singleSkeletonRadio.setChecked(true);
                validate();
                return true;
            }
        });
        this.animationSelectBox.getScrollPane().getList().addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                singleAnimationRadio.setChecked(true);
                validate();
                return true;
            }
        });
        this.skinSelectBox.getScrollPane().getList().addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                singleSkinRadio.setChecked(true);
                validate();
                return true;
            }
        });
        EventListener skeletonScopeListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (togetherRadio.isChecked()) {
                    if (!currentRadio.isChecked()) {
                        if (!currentSkinRadio.isChecked()) {
                            boolean disableAutoCheck = false;
                            allRadio.setProgrammaticChangeEvents(disableAutoCheck);
                            disableAutoCheck = false;
                            currentRadio.setProgrammaticChangeEvents(disableAutoCheck);
                            disableAutoCheck = false;
                            singleAnimationRadio.setProgrammaticChangeEvents(disableAutoCheck);
                        }
                        currentRadio.setChecked(true);
                        boolean restoreAutoCheck = true;
                        allRadio.setProgrammaticChangeEvents(restoreAutoCheck);
                        restoreAutoCheck = true;
                        currentRadio.setProgrammaticChangeEvents(restoreAutoCheck);
                        restoreAutoCheck = true;
                        currentRadio.setProgrammaticChangeEvents(restoreAutoCheck);
                    }
                    if (!currentSkinRadio.isChecked()) {
                        currentSkinRadio.setChecked(true);
                    }
                }
                if (separateRadio.isChecked()) {
                    if (skeletonSelectBox.getItems().size > 1) {
                        if (singleAnimationRadio.isChecked()) {
                            currentRadio.setChecked(true);
                        }
                        if (singleSkinRadio.isChecked()) {
                            currentSkinRadio.setChecked(true);
                        }
                    }
                }
            }
        });
        this.togetherRadio.addListener(skeletonScopeListener);
        this.separateRadio.addListener(skeletonScopeListener);
        this.singleSkeletonRadio.addListener(skeletonScopeListener);
        EventListener animationScopeListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if ((allRadio.isChecked() || singleAnimationRadio.isChecked()) && togetherRadio.isChecked()) {
                    separateRadio.setChecked(true);
                }
            }
        });
        this.currentRadio.addListener(animationScopeListener);
        this.allRadio.addListener(animationScopeListener);
        this.singleAnimationRadio.addListener(animationScopeListener);
        this.animationSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (singleFileOutputField.hasParent()) {
                    Gdx.app.postRunnable(new Runnable() {
                        @Override
                        public void run() {
                            FilePathField file = ExportImagePanel.this.singleFileOutputField;
                            FileHandle fileHandle = new FileHandle(file.textField.getText());
                            if (!fileHandle.isDirectory() && fileHandle.parent().isDirectory()) {
                                ExportImagePanel.this.singleFileOutputField.setPath(ExportImagePanel.this.singleFileOutputField.normalizePath(fileHandle.parent().path()));
                            }
                        }
                    });
                }
            }
        });
        EventListener skinScopeListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if ((allSkinsRadio.isChecked() || allNoneRadio.isChecked() || singleSkinRadio.isChecked()) && togetherRadio.isChecked()) {
                    separateRadio.setChecked(true);
                }
            }
        });
        this.currentSkinRadio.addListener(skinScopeListener);
        this.allSkinsRadio.addListener(skinScopeListener);
        this.allNoneRadio.addListener(skinScopeListener);
        this.singleSkinRadio.addListener(skinScopeListener);
        this.togetherRadio.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (singleAnimationRadio.isChecked()) {
                    currentRadio.setChecked(true);
                }
                if (singleSkinRadio.isChecked()) {
                    currentSkinRadio.setChecked(true);
                }
            }
        });
        EventListener animSkinRefreshListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                refreshAnimationAndSkinItems();
            }
        });
        this.skeletonSelectBox.addListener(animSkinRefreshListener);
        this.singleSkeletonRadio.addListener(animSkinRefreshListener);
        this.separateRadio.addListener(animSkinRefreshListener);
        this.exportTypeSelectBox.addListener(animSkinRefreshListener);
        EventListener skeletonRefreshListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                refreshSkeletonItems();
            }
        });
        this.currentRadio.addListener(skeletonRefreshListener);
        this.exportTypeSelectBox.addListener(skeletonRefreshListener);
        this.defaultsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                resetToDefaults();
            }
        });
        EventListener fitSizeFocusListener = new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                NumericTextField sizeField = (NumericTextField)actor;
                if (!focused && sizeField.getText().length() > 0) {
                    int size = (int)sizeField.getValue();
                    sizeField.setText(size <= 0 ? "" : Integer.toString(size));
                }
            }
        };
        this.fitWidthField.addListener(fitSizeFocusListener);
        this.fitHeightField.addListener(fitSizeFocusListener);
        this.othersCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!(imagesCheckBox.isChecked() || bonesCheckBox.isChecked() || othersCheckBox.isChecked())) {
                    imagesCheckBox.toggle();
                }
            }
        });
        this.imagesCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!(imagesCheckBox.isChecked() || bonesCheckBox.isChecked() || othersCheckBox.isChecked())) {
                    bonesCheckBox.toggle();
                }
            }
        });
        this.bonesCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!(imagesCheckBox.isChecked() || bonesCheckBox.isChecked() || othersCheckBox.isChecked())) {
                    imagesCheckBox.toggle();
                }
            }
        });
        this.fpsSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                fpsHintLabel.setText(Math.round(1.0f / fpsSlider.value * 1000.0f) / 1000.0f + " " + EditorGlobals.localize("seconds/frame"));
            }
        });
        this.previewButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ExportImagePanel.this.exportDialog.exportPreviewPanel.setVisible(previewButton.isChecked());
            }
        });
        this.packCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                packSettingsButton.setVisible(packCheckBox.isChecked());
            }
        });
        this.packSettingsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                new TexturePackerSettingsDialog(false, false) {
                    @Override
                    public void hide(Action action) {
                        super.hide(action);
                        ExportImagePanel.this.rebuildOptions();
                    }
                }.show(EditorGlobals.stage);
            }
        });
        EventListener rangeChangeListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                PlaybackControlsBar playbackBar = playbackControlsBar;
                playbackControlsBar.setFrameCount(playbackBar.frameCount, false);
                ExportImagePanel.this.exportDialog.exportPreviewPanel.requestRefresh();
            }
        });
        this.rangeStartField.addListener(rangeChangeListener);
        this.rangeEndField.addListener(rangeChangeListener);
        EventListener rangeFocusListener = (EventListener)(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (!focused) {
                    PlaybackControlsBar controlsBar = playbackControlsBar;
                    playbackControlsBar.setFrameCount(controlsBar.frameCount, true);
                    ExportImagePanel.this.exportDialog.exportPreviewPanel.requestRefresh();
                }
            }
        });
        this.rangeStartField.addListener(rangeFocusListener);
        this.rangeEndField.addListener(rangeFocusListener);
        this.rangeCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (rangeCheckBox.isChecked()) {
                    rangeStartField.setValue(0.0f);
                    PlaybackControlsBar controlsBar = playbackControlsBar;
                    rangeEndField.setValue(Math.max(0, controlsBar.frameCount - 1));
                }
                PlaybackControlsBar playbackBar = playbackControlsBar;
                playbackControlsBar.frameSlider.setRange(0.0f, Math.max(0, playbackBar.frameCount - 1));
            }
        });
        this.cropCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (cropCheckBox.isChecked()) {
                    ExportImagePanel.this.exportDialog.exportPreviewPanel.isAutoCropPending = true;
                    ExportImagePanel.this.exportDialog.exportPreviewPanel.requestRefresh();
                }
            }
        });
        EventListener previewListener = (EventListener)this.exportDialog.exportPreviewPanel.changeListener;
        this.addListener(previewListener);
        this.playbackControlsBar.frameSlider.addListener(previewListener);
        EventListener valueChangeListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                playbackControlsBar.frameSlider.setValue(0.0f);
            }
        });
        this.exportTypeSelectBox.addListener(valueChangeListener);
        this.togetherRadio.addListener(valueChangeListener);
        this.separateRadio.addListener(valueChangeListener);
        this.singleSkeletonRadio.addListener(valueChangeListener);
        this.skeletonSelectBox.addListener(valueChangeListener);
        this.currentRadio.addListener(valueChangeListener);
        this.allRadio.addListener(valueChangeListener);
        this.singleAnimationRadio.addListener(valueChangeListener);
        this.animationSelectBox.addListener(valueChangeListener);
        this.currentSkinRadio.addListener(valueChangeListener);
        this.allSkinsRadio.addListener(valueChangeListener);
        this.singleSkinRadio.addListener(valueChangeListener);
        this.skinSelectBox.addListener(valueChangeListener);
        this.changeListener = new ExportOutputPathSyncListener(this);
        this.exportTypeSelectBox.addListener(this.changeListener);
        this.togetherRadio.addListener(this.changeListener);
        this.separateRadio.addListener(this.changeListener);
        this.singleSkeletonRadio.addListener(this.changeListener);
        this.skeletonSelectBox.addListener(this.changeListener);
        this.allRadio.addListener(this.changeListener);
        this.allSkinsRadio.addListener(this.changeListener);
        this.allNoneRadio.addListener(this.changeListener);
        this.outputTypeSelectBox.addListener(this.changeListener);
        this.sizeModeSelectBox.addListener(this.changeListener);
        this.packCheckBox.addListener(this.changeListener);
        this.exportTypeSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ExportImagePanel.this.exportDialog.resizeToFit();
            }
        });
        this.padLeft(1.0f);
    }

    public void rebuildOptions() {
        this.updatingUi = false;
        Stage stage = EditorGlobals.stage;
        this.focusedActor = stage.getKeyboardFocus();
        if (this.focusedActor instanceof TextField) {
            this.savedCursorPosition = ((TextField)this.focusedActor).getCursorPosition();
        }
        this.clearChildren();
        this.addTitle(this.panelTitle);
        this.add(EditorGlobals.localize("Export type:"));
        Table table = EditorGlobals.rowTable(5, this.exportTypeSelectBox);
        table.add(this.defaultsButton).expandX().right().padLeft(-7.0f);
        table.add(this.previewButton);
        this.add(table).growX().row();
        this.refreshSkeletonItems();
        if (this.skeletonSelectBox.getItems().size > 1) {
            this.add(EditorGlobals.localize("Skeletons:"));
            table = EditorGlobals.rowTable(10);
            table.add(this.togetherRadio);
            table.add(this.separateRadio);
            table.add(this.singleSkeletonRadio);
            table.add(this.skeletonSelectBox).padLeft(-11.0f).padRight(-7.0f).minWidth(0.0f).maxWidth(EditorGlobals.scaleCeil(150.0f));
            this.add(table).row();
        }
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
            if (this.animationSelectBox.getItems().size > 1 || this.separateRadio.isChecked()) {
                this.add(EditorGlobals.localize("Animations:"));
                table = EditorGlobals.rowTable(10);
                if (this.currentRadio.isVisible()) {
                    table.add(this.currentRadio);
                }
                table.add(this.allRadio);
                if (this.skeletonSelectBox.getItems().size == 1 || this.singleSkeletonRadio.isChecked()) {
                    table.add(this.singleAnimationRadio);
                    table.add(this.animationSelectBox).padLeft(-11.0f).padRight(-7.0f).minWidth(0.0f).maxWidth(EditorGlobals.scaleCeil(150.0f));
                }
                this.add(table).row();
            }
        }
        if (this.currentSkinRadio.isVisible() || this.allSkinsRadio.isVisible() || this.allNoneRadio.isVisible()) {
            this.add(EditorGlobals.localize("Skins:"));
            table = EditorGlobals.rowTable(10, this.currentSkinRadio, this.allSkinsRadio, this.allNoneRadio);
            if (this.singleSkeletonRadio.isChecked()) {
                table.add(this.singleSkinRadio);
                table.add(this.skinSelectBox).padLeft(-11.0f).padRight(-7.0f).minWidth(0.0f).maxWidth(EditorGlobals.scaleCeil(150.0f));
            }
            this.add(table).row();
        }
        boolean hasMultipleOutputs = this.separateRadio.isChecked() && this.skeletonSelectBox.getItems().size > 1 || this.allRadio.isChecked() && this.animationSelectBox.getItems().size > 1 || this.allSkinsRadio.isChecked() && this.skinSelectBox.getItems().size > 1 || this.allNoneRadio.isChecked() && this.skinSelectBox.getItems().size > 0;
        boolean isCurrentPose = !hasMultipleOutputs && this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Current pose"));
        boolean canSingleFile = hasMultipleOutputs || this.supportsMultiFrameFile || !this.supportsMultiFrameFile && this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"));
        boolean showOutputType = this.supportsMultiFrameFile && canSingleFile && (hasMultipleOutputs || this.supportsFilePerFrame && !isCurrentPose);
        boolean showMaximumBounds = showOutputType && hasMultipleOutputs && !this.isSingleOutputSelected();
        Array<String> list = new Array<>();
        if (showOutputType) {
            if (canSingleFile) {
                list.add(EditorGlobals.localize("Single file"));
            }
            if (hasMultipleOutputs) {
                list.add(EditorGlobals.localize("File per animation"));
            }
            if (this.supportsFilePerFrame && !isCurrentPose) {
                list.add(EditorGlobals.localize("File per frame"));
            }
            boolean wasEmpty = this.outputTypeSelectBox.getItems().isEmpty();
            this.outputTypeSelectBox.setItems(list);
            if (wasEmpty) {
                if (hasMultipleOutputs) {
                    this.outputTypeSelectBox.setSelected(EditorGlobals.localize("File per animation"));
                } else {
                    this.outputTypeSelectBox.setSelectedIndex(0);
                }
            }
            this.add(EditorGlobals.localize("Output type:"));
            table = EditorGlobals.rowTable(5, this.outputTypeSelectBox);
            if (showMaximumBounds) {
                table.add(this.maximumBoundsCheckBox).padLeft(-2.0f);
            }
            this.add(table).row();
        } else {
            if (this.supportsLayers) {
                list.add(EditorGlobals.localize("Layers"));
                list.add(EditorGlobals.localize("Frame"));
            } else {
                list.add(EditorGlobals.localize("Single file"));
            }
            this.outputTypeSelectBox.setItems(list);
            boolean showBoundsCheckBox = hasMultipleOutputs && !this.supportsMultiFrameFile;
            if (showBoundsCheckBox || this.supportsLayers) {
                this.add(EditorGlobals.localize("Output type:"));
                table = EditorGlobals.rowTable(5);
                if (this.supportsLayers) {
                    table.add(this.outputTypeSelectBox);
                }
                if (showBoundsCheckBox) {
                    this.add(this.maximumBoundsCheckBox).padLeft(this.supportsLayers ? -2.0f : 0.0f);
                }
                this.add(table).row();
            }
        }
        boolean showRepeat = this.isAnimatedFormat && this.supportsMultiFrameFile && !this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("File per frame")) && this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"));
        boolean showPause = this.isAnimatedFormat && this.supportsMultiFrameFile;
        boolean useFolderOutput = !this.packCheckBox.isChecked() && canSingleFile && (!this.supportsMultiFrameFile || !this.isSingleOutputSelected());
        boolean usePrefix = useFolderOutput && !hasMultipleOutputs && (!this.supportsMultiFrameFile || this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("File per frame")));
        if (useFolderOutput) {
            if (usePrefix) {
                this.add(EditorGlobals.localize("Output prefix:"));
                this.add(this.singleFileOutputField).growX().row();
            } else {
                this.add(EditorGlobals.localize("Output folder:"));
                this.add(this.folderOutputField).growX().row();
            }
        } else {
            this.add(EditorGlobals.localize("Output file:"));
            this.add(this.fileOutputField).growX().row();
        }
        if (showRepeat) {
            this.add(EditorGlobals.localize("Animation repeat:"));
            this.add(this.repeatSlider).row();
        }
        if (showPause) {
            boolean resetPause = this.pauseSlider.value == 0.1f && this.pauseSlider.slider.getMinValue() == 0.1f && this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"));
            this.pauseSlider.setRange(this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation")) ? 0.0f : 0.1f, 6.0f);
            this.pauseSlider.maxValue = Integer.MAX_VALUE;
            if (resetPause) {
                this.pauseSlider.setValue(0.0f);
            }
            this.add(new Label(EditorGlobals.localize("Pause after:"), EditorGlobals.skin)).padLeft(-2.0f);
            this.add(EditorGlobals.rowTable(5, this.pauseSlider, new Label(EditorGlobals.localize("seconds"), EditorGlobals.skin, "default", Color.LIGHT_GRAY))).row();
        }
        this.add(EditorGlobals.localize("Render:"));
        table = EditorGlobals.rowTable(10, this.bonesCheckBox, this.imagesCheckBox, this.othersCheckBox, this.linearFilteringCheckBox);
        this.add(table).row();
        this.add(EditorGlobals.localize("Multisample AA:"));
        this.add(this.msaaSelectBox).row();
        this.add(EditorGlobals.localize("Viewport:"));
        this.add(this.cropRowTable).row();
        this.add(EditorGlobals.localize("Size:"));
        table = EditorGlobals.rowTable(5);
        table.add(this.sizeModeSelectBox).padRight(-7.0f);
        if (this.sizeModeSelectBox.getSelection().first().equals(EditorGlobals.localize("Scale"))) {
            table.add(this.scaleSlider);
        } else {
            table.add(this.fitWidthField).width(EditorGlobals.scaleCeil(50.0f));
            table.add("x").padTop(-2.0f);
            table.add(this.fitHeightField).width(EditorGlobals.scaleCeil(50.0f));
            table.add(this.enlargeCheckBox);
            table.add(this.padCheckBox);
        }
        this.add(table).row();
        if (this.playbackControlsBar.frameCount > 1) {
            this.add((this.isLayersOutput() ? EditorGlobals.localize("Layers:") : EditorGlobals.localize("Frames:")));
            this.add(this.rangeRowTable).row();
        }
        this.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz"))).pad(4.0f, 0.0f, 3.0f, 3.0f).height(1.0f).fillX().colspan(2).row();
    }

    private boolean isSingleOutputSelected() {
        String text = this.outputTypeSelectBox.getSelection().first();
        return text.equals(EditorGlobals.localize("Single file")) || text.equals(EditorGlobals.localize("Frame")) || text.equals(EditorGlobals.localize("Layers"));
    }

    protected void resetToDefaults() {
        this.exportTypeSelectBox.setSelected(EditorGlobals.localize("Animation"));
        this.togetherRadio.setChecked(true);
        this.currentRadio.setChecked(true);
        this.currentSkinRadio.setChecked(true);
        this.outputTypeSelectBox.setSelected(EditorGlobals.localize("File per animation"));
        String text = this.outputTypeSelectBox.getSelection().first();
        if (text != null && !text.equals(EditorGlobals.localize("File per animation"))) {
            this.outputTypeSelectBox.setSelectedIndex(0);
        }
        this.repeatSlider.setValue(1.0f);
        this.pauseSlider.setValue(0.0f);
        this.maximumBoundsCheckBox.setChecked(false);
        this.imagesCheckBox.setChecked(true);
        this.bonesCheckBox.setChecked(false);
        this.othersCheckBox.setChecked(false);
        this.linearFilteringCheckBox.setChecked(EditorGlobals.advancedPrefs.linearFiltering);
        this.msaaSelectBox.setSelected(EditorGlobals.advancedPrefs.msaa + "x");
        this.sizeModeSelectBox.setSelected(EditorGlobals.localize("Scale"));
        this.enlargeCheckBox.setChecked(false);
        this.padCheckBox.setChecked(true);
        this.scaleSlider.setValue(100.0f);
        this.fitWidthField.setText("");
        this.fitHeightField.setText("");
        this.backgroundColorButton.setColor(this.backgroundColor.set(1.0f, 1.0f, 1.0f, 1.0f));
        this.fpsSlider.setValue(20.0f);
        this.includeLastFrameCheckBox.setChecked(false);
        this.packCheckBox.setChecked(false);
        this.playbackControlsBar.frameSlider.setValue(0.0f);
        this.cropCheckBox.setChecked(false);
        this.cropXField.setText("0");
        this.cropYField.setText("0");
        this.cropWidthField.setText("");
        this.cropHeightField.setText("");
        this.rangeCheckBox.setChecked(false);
        this.rangeStartField.setText("");
        this.rangeEndField.setText("");
    }

    final void refreshSkeletonItems() {
        Array<String> skeletonNames = this.skeletonSelectBox.getItems();
        skeletonNames.clear();
        for (int j = this.skeletons.size - 1; j >= 0; --j) {
            SkeletonModel skeleton = this.skeletons.get(j);
            if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"))) {
                boolean hasExportableAnimation = false;
                int animationCount = skeleton.animations.size;
                for (int k = 0; k < animationCount; ++k) {
                    AnimationModel animation = skeleton.animations.get(k);
                    if (animation.exportEnabled) {
                        hasExportableAnimation = true;
                        break;
                    }
                }
                if (!hasExportableAnimation) continue;
            }
            skeletonNames.add(skeleton.name);
        }
        this.skeletonSelectBox.setItems(skeletonNames);
    }

    final void refreshAnimationAndSkinItems() {
        this.animationSelectBox.getItems().clear();
        this.skinSelectBox.getItems().clear();
        if (this.skeletonSelectBox.getItems().isEmpty()) {
            return;
        }
        boolean hasCurrentAnimation = false;
        boolean hasSkins = false;
        if (this.singleSkeletonRadio.isChecked() || this.skeletonSelectBox.getItems().size == 1) {
            SkeletonModel skeleton = EditorGlobals.editor.project.findSkeleton(this.skeletonSelectBox.getSelection().first());
            AnimationModel currentAnimation = skeleton.getSelectedAnimation(false);
            hasCurrentAnimation = currentAnimation != null && currentAnimation.exportEnabled;
            for (AnimationModel animation : skeleton.animations) {
                if (!animation.exportEnabled) continue;
                this.animationSelectBox.getItems().add(animation.getFullPath());
            }
            this.animationSelectBox.getItems().sort(ModelComparator.naturalComparator);
            this.animationSelectBox.setItems(this.animationSelectBox.getItems());
            hasSkins = skeleton.skins.notEmpty();
            if (hasSkins) {
                this.skinSelectBox.getItems().add("");
                for (SkinModel skin : skeleton.skins) {
                    this.skinSelectBox.getItems().add(skin.getFullPath());
                }
            }
            this.skinSelectBox.getItems().sort(ModelComparator.naturalComparator);
            this.skinSelectBox.setItems(this.skinSelectBox.getItems());
        } else {
            for (String skeletonName : this.skeletonSelectBox.getItems()) {
                SkeletonModel listedSkeleton = EditorGlobals.editor.project.findSkeleton(skeletonName);
                if (listedSkeleton.skins.notEmpty()) {
                    hasSkins = true;
                    if (hasCurrentAnimation) break;
                }
                AnimationModel activeAnimation = listedSkeleton.getSelectedAnimation(false);
                if (activeAnimation == null || !activeAnimation.exportEnabled) continue;
                hasCurrentAnimation = true;
                if (hasSkins) {
                    break;
                }
            }
        }
        this.animationSelectBox.setVisible(this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation")) && this.animationSelectBox.getItems().size > 1);
        this.currentRadio.setVisible(hasCurrentAnimation);
        if (!this.currentRadio.isVisible() && this.currentRadio.isChecked()) {
            this.singleAnimationRadio.setChecked(true);
        }
        this.allRadio.setVisible(this.animationSelectBox.isVisible() || this.separateRadio.isChecked());
        this.singleAnimationRadio.setVisible(this.animationSelectBox.isVisible());
        if (!this.singleAnimationRadio.isVisible() && this.singleAnimationRadio.isChecked()) {
            this.currentRadio.setChecked(true);
        }
        this.skinSelectBox.setVisible(this.skinSelectBox.getItems().notEmpty());
        this.singleSkinRadio.setVisible(this.skinSelectBox.isVisible());
        if (!this.singleSkinRadio.isVisible() && this.singleSkinRadio.isChecked()) {
            this.currentSkinRadio.setChecked(true);
        }
        this.currentSkinRadio.setVisible(hasSkins);
        this.allSkinsRadio.setVisible(hasSkins);
        this.allNoneRadio.setVisible(hasSkins);
    }

    @Override
    public final boolean validateSettings() {
        if (this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation")) && !this.hasExportableAnimations()) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Unable to export"), EditorGlobals.localize("No skeletons contain animations that can be exported."), this.exportDialog);
            return false;
        }
        if (this.folderOutputField.hasParent()) {
            if (this.folderOutputField.textField.getText().isEmpty()) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an output folder."), this.exportDialog);
                return false;
            }
        }
        if (this.fileOutputField.hasParent()) {
            if (this.fileOutputField.textField.getText().isEmpty()) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an output file."), this.exportDialog);
                return false;
            }
        }
        if (this.singleFileOutputField.hasParent()) {
            if (this.singleFileOutputField.textField.getText().isEmpty()) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an output file prefix."), this.exportDialog);
                return false;
            }
        }
        return true;
    }

    public final boolean hasExportableAnimations() {
        if (this.singleSkeletonRadio.isChecked() || this.skeletonSelectBox.getItems().size == 1) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.findSkeleton(this.skeletonSelectBox.getSelection().first());
            if (skeletonModel == null) return false;
            return this.skeletonHasExportableAnimation(skeletonModel);
        }
        for (SkeletonModel skeleton : this.skeletons) {
            if (!skeleton.visible && this.togetherRadio.isChecked() || !this.skeletonHasExportableAnimation(skeleton)) continue;
            return true;
        }
        return false;
    }

    protected final void restoreFocus() {
        if (this.focusedActor != null && this.focusedActor.hasParent()) {
            EditorGlobals.ui.selectSearchOnFocus = false;
            EditorGlobals.stage.setKeyboardFocus(this.focusedActor);
            EditorGlobals.ui.selectSearchOnFocus = true;
            if (this.focusedActor instanceof TextField) {
                ((TextField)this.focusedActor).setCursorPosition(this.savedCursorPosition);
            }
        }
    }

    private boolean skeletonHasExportableAnimation(SkeletonModel skeletonModel) {
        if (this.singleAnimationRadio.isChecked()) {
            return this.animationSelectBox.getItems().notEmpty();
        }
        if (this.currentRadio.isChecked()) {
            AnimationModel currentAnimation = skeletonModel.getSelectedAnimation(false);
            return currentAnimation != null && currentAnimation.exportEnabled;
        }
        int animationCount = skeletonModel.animations.size;
        for (int j = 0; j < animationCount; ++j) {
            if (!skeletonModel.animations.get(j).exportEnabled) continue;
            return true;
        }
        return false;
    }

    public final boolean isLayersOutput() {
        if (!this.supportsLayers) return false;
        return this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Layers"));
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        this.rangeFieldsCell.setActor(this.rangeCheckBox.isChecked() ? this.rangeFieldsTable : null);
        this.cropFieldsCell.setActor(this.cropCheckBox.isChecked() ? this.cropFieldsTable : null);
        super.draw(gdxBatch, parentAlpha);
    }

    @Override
    public final void onPanelShown(ExportPanelBase exportPanelBase) {
        ExportImagePanel panel = this;
        ExportPreviewPanel previewPanel = this.exportDialog.exportPreviewPanel;
        this.exportDialog.exportPreviewPanel.isAutoCropPending = false;
        previewPanel.exportImagePanel = panel;
        previewPanel.contentCell.setActor(panel.playbackControlsBar);
        this.exportDialog.exportPreviewPanel.setVisible(this.previewButton.isChecked());
        this.skeletons.clear();
        this.skeletons.addAll(EditorGlobals.editor.project.getExportSkeletons());
        this.refreshSkeletonItems();
        this.refreshAnimationAndSkinItems();
        this.rebuildOptions();
    }

    @Override
    public final void onPanelHidden(ExportPanelBase nextPanel) {
        this.skeletons.clear();
    }

    public final void loadExportImage(ExportImage exportImage) {
        this.exportTypeSelectBox.setSelected(exportImage.isCurrentExport() ? EditorGlobals.localize("Current pose") : EditorGlobals.localize("Animation"));
        if (exportImage.skeletonType == ExportScopeType.all) {
            this.togetherRadio.setChecked(true);
        } else if (exportImage.skeletonType == ExportScopeType.separate) {
            this.separateRadio.setChecked(true);
        } else {
            this.singleSkeletonRadio.setChecked(true);
            this.skeletonSelectBox.setSelected(exportImage.skeleton);
        }
        if (exportImage.animationType == ExportScopeType.current) {
            this.currentRadio.setChecked(true);
        } else if (exportImage.animationType == ExportScopeType.all) {
            this.allRadio.setChecked(true);
        } else {
            this.singleAnimationRadio.setChecked(true);
            this.animationSelectBox.setSelected(exportImage.animation);
        }
        if (exportImage.skinType == ExportScopeType.current) {
            this.currentSkinRadio.setChecked(true);
        } else if (exportImage.skinType == ExportScopeType.all) {
            if (exportImage.skinNone) {
                this.allNoneRadio.setChecked(true);
            } else {
                this.allSkinsRadio.setChecked(true);
            }
        } else {
            this.singleSkinRadio.setChecked(true);
            this.skinSelectBox.setSelected(exportImage.skin == null ? "" : exportImage.skin);
        }
        if (this.supportsMultiFrameFile) {
            ExportMultiOutput exportMultiOutput = (ExportMultiOutput)exportImage;
            if (exportMultiOutput.outputType == null) {
                exportMultiOutput.outputType = ExportOutputType.singleFile;
            }
            switch (exportMultiOutput.outputType) {
                case singleFile:
                    this.outputTypeSelectBox.setSelected(EditorGlobals.localize("Single file"));
                    if (this.outputTypeSelectBox.getSelection().first() != null) break;
                    this.outputTypeSelectBox.setSelected(EditorGlobals.localize("Frame"));
                    break;
                case frame:
                    this.outputTypeSelectBox.setSelected(EditorGlobals.localize("Frame"));
                    break;
                case layers:
                    this.outputTypeSelectBox.setSelected(EditorGlobals.localize("Layers"));
                    break;
                case filePerAnimation:
                    this.outputTypeSelectBox.setSelected(EditorGlobals.localize("File per animation"));
                    break;
                case filePerFrame:
                    this.outputTypeSelectBox.setSelected(EditorGlobals.localize("File per frame"));
                    break;
            }
            if (this.isAnimatedFormat) {
                this.pauseSlider.setValue(((ExportAnimation)exportMultiOutput).animationPause);
            }
        }
        this.maximumBoundsCheckBox.setChecked(exportImage.maxBounds);
        this.enlargeCheckBox.setChecked(exportImage.enlarge);
        this.padCheckBox.setChecked(exportImage.pad);
        this.imagesCheckBox.setChecked(exportImage.renderImages);
        this.bonesCheckBox.setChecked(exportImage.renderBones);
        this.othersCheckBox.setChecked(exportImage.renderOthers);
        if (exportImage.scale > 0.0f) {
            this.sizeModeSelectBox.setSelected(EditorGlobals.localize("Scale"));
            this.scaleSlider.setValue(exportImage.scale);
            this.fitWidthField.setText("");
            this.fitHeightField.setText("");
            this.enlargeCheckBox.setChecked(false);
            this.padCheckBox.setChecked(false);
        } else {
            this.sizeModeSelectBox.setSelected(EditorGlobals.localize("Fit"));
            this.scaleSlider.setValue(100.0f);
            if (exportImage.fitWidth == 0) {
                this.fitWidthField.setText("");
            } else {
                this.fitWidthField.setValue(exportImage.fitWidth);
            }
            if (exportImage.fitHeight == 0) {
                this.fitHeightField.setText("");
            } else {
                this.fitHeightField.setValue(exportImage.fitHeight);
            }
            this.enlargeCheckBox.setChecked(exportImage.enlarge);
            this.padCheckBox.setChecked(exportImage.pad);
        }
        this.linearFilteringCheckBox.setChecked(exportImage.linearFiltering);
        this.msaaSelectBox.setSelected(exportImage.msaa + "x");
        this.backgroundColor.set(exportImage.background == null ? Color.WHITE : exportImage.background);
        this.backgroundColorButton.setColor(this.backgroundColor);
        this.fpsSlider.setValue(exportImage.fps);
        this.includeLastFrameCheckBox.setChecked(exportImage.lastFrame);
        this.cropXField.setValue(exportImage.cropX);
        this.cropYField.setValue(exportImage.cropY);
        if (exportImage.cropWidth <= 0) {
            this.cropWidthField.setText("");
        } else {
            this.cropWidthField.setValue(exportImage.cropWidth);
        }
        if (exportImage.cropHeight <= 0) {
            this.cropHeightField.setText("");
        } else {
            this.cropHeightField.setValue(exportImage.cropHeight);
        }
        this.cropCheckBox.setProgrammaticChangeEvents(false);
        this.cropCheckBox.setChecked(this.cropWidthField.getText().length() > 0 && this.cropHeightField.getText().length() > 0);
        this.cropCheckBox.setProgrammaticChangeEvents(true);
        if (exportImage.rangeStart < 0) {
            this.rangeStartField.setText("");
        } else {
            this.rangeStartField.setValue(exportImage.rangeStart);
        }
        if (exportImage.rangeEnd < 0) {
            this.rangeEndField.setText("");
        } else {
            this.rangeEndField.setValue(exportImage.rangeEnd);
        }
        this.rangeCheckBox.setChecked(this.rangeStartField.getText().length() > 0 && this.rangeEndField.getText().length() > 0 && this.rangeEndField.getValue() >= this.rangeStartField.getValue());
        boolean hasMultipleOutputs = this.separateRadio.isChecked() && this.skeletonSelectBox.getItems().size > 1 || this.allRadio.isChecked() && this.animationSelectBox.getItems().size > 1 || this.allSkinsRadio.isChecked() && this.skinSelectBox.getItems().size > 1 || this.allNoneRadio.isChecked() && this.skinSelectBox.getItems().size > 0;
        boolean canSingleFile = hasMultipleOutputs || this.supportsMultiFrameFile || !this.supportsMultiFrameFile && this.exportTypeSelectBox.getSelected().equals(EditorGlobals.localize("Animation"));
        boolean useFolderOutput = !this.packCheckBox.isChecked() && canSingleFile && (!this.supportsMultiFrameFile || !this.isSingleOutputSelected());
        boolean usePrefix = useFolderOutput && !hasMultipleOutputs && (!this.supportsMultiFrameFile || this.outputTypeSelectBox.getSelected().equals(EditorGlobals.localize("File per frame")));
        if (useFolderOutput) {
            if (usePrefix) {
                this.singleFileOutputField.setPath(exportImage.output);
            } else {
                this.folderOutputField.setPath(exportImage.output);
            }
        } else {
            this.fileOutputField.setPath(exportImage.output);
        }
    }

    protected void fillExportImage(ExportImage exportImage) {
        exportImage.exportType = this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Current pose")) ? "current" : "animation";
        if (this.singleSkeletonRadio.isChecked() || this.skeletonSelectBox.getItems().size == 1) {
            exportImage.skeletonType = ExportScopeType.single;
            exportImage.skeleton = this.skeletonSelectBox.getSelection().first();
        } else if (this.togetherRadio.isChecked()) {
            exportImage.skeletonType = ExportScopeType.all;
        } else if (this.separateRadio.isChecked()) {
            exportImage.skeletonType = ExportScopeType.separate;
        }
        if (this.singleAnimationRadio.isChecked()) {
            exportImage.animationType = ExportScopeType.single;
            exportImage.animation = this.animationSelectBox.getSelection().first();
        } else if (this.currentRadio.isChecked()) {
            exportImage.animationType = ExportScopeType.current;
        } else if (this.allRadio.isChecked()) {
            exportImage.animationType = ExportScopeType.all;
        }
        if (this.currentSkinRadio.isChecked()) {
            exportImage.skinType = ExportScopeType.current;
        } else if (this.singleSkinRadio.isChecked()) {
            exportImage.skinType = ExportScopeType.single;
            String skinName = this.skinSelectBox.getSelection().first();
            exportImage.skin = skinName == null || skinName.isEmpty() ? null : this.skinSelectBox.getSelection().first();
        } else if (this.allSkinsRadio.isChecked() || this.allNoneRadio.isChecked()) {
            exportImage.skinType = ExportScopeType.all;
            exportImage.skinNone = this.allNoneRadio.isChecked();
        }
        boolean hasMultipleOutputs = this.separateRadio.isChecked() && this.skeletonSelectBox.getItems().size > 1 || this.allRadio.isChecked() && this.animationSelectBox.getItems().size > 1 || this.allSkinsRadio.isChecked() && this.skinSelectBox.getItems().size > 1 || this.allNoneRadio.isChecked() && this.skinSelectBox.getItems().size > 0;
        boolean isCurrentPose = !hasMultipleOutputs && this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Current pose"));
        boolean canSingleFile = hasMultipleOutputs || this.supportsMultiFrameFile || !this.supportsMultiFrameFile && this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"));
        boolean showOutputType = this.supportsMultiFrameFile && canSingleFile && (hasMultipleOutputs || this.supportsFilePerFrame && !isCurrentPose);
        boolean showMaximumBounds = showOutputType && hasMultipleOutputs && !this.isSingleOutputSelected();
        boolean showRepeat = this.isAnimatedFormat && this.supportsMultiFrameFile && !this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("File per frame")) && this.exportTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Animation"));
        boolean showPause = this.isAnimatedFormat && this.supportsMultiFrameFile;
        boolean useFolderOutput = !this.packCheckBox.isChecked() && canSingleFile && (!this.supportsMultiFrameFile || !this.isSingleOutputSelected());
        boolean usePrefix = useFolderOutput && !hasMultipleOutputs && (!this.supportsMultiFrameFile || this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("File per frame")));
        if (showOutputType) {
            ExportMultiOutput multiOutput = (ExportMultiOutput)exportImage;
            if (this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("Single file"))) {
                multiOutput.outputType = ExportOutputType.singleFile;
            } else if (this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("File per animation"))) {
                multiOutput.outputType = ExportOutputType.filePerAnimation;
            } else if (this.outputTypeSelectBox.getSelection().first().equals(EditorGlobals.localize("File per frame"))) {
                multiOutput.outputType = ExportOutputType.filePerFrame;
            } else {
                throw new RuntimeException();
            }
            if (showMaximumBounds) {
                exportImage.maxBounds = this.maximumBoundsCheckBox.isChecked();
            }
        } else {
            if (exportImage instanceof ExportMultiOutput) {
                ExportMultiOutput layeredOutput = (ExportMultiOutput)exportImage;
                if (this.outputTypeSelectBox.getSelected().equals(EditorGlobals.localize("Frame"))) {
                    layeredOutput.outputType = ExportOutputType.frame;
                } else if (this.outputTypeSelectBox.getSelected().equals(EditorGlobals.localize("Layers"))) {
                    layeredOutput.outputType = ExportOutputType.layers;
                } else {
                    layeredOutput.outputType = ExportOutputType.singleFile;
                }
            }
            if (hasMultipleOutputs && !this.supportsMultiFrameFile) {
                exportImage.maxBounds = this.maximumBoundsCheckBox.isChecked();
            }
        }
        if (useFolderOutput) {
            if (usePrefix) {
                exportImage.output = this.singleFileOutputField.getPath();
            } else {
                FilePathField folderField = this.folderOutputField;
                exportImage.output = folderField.textField.getText();
            }
        } else {
            exportImage.output = this.fileOutputField.getPath();
        }
        if (showRepeat) {
            ((ExportAnimation)exportImage).animationRepeat = (int)this.repeatSlider.value;
        }
        if (showPause) {
            ((ExportAnimation)exportImage).animationPause = this.pauseSlider.value;
        }
        exportImage.renderImages = this.imagesCheckBox.isChecked();
        exportImage.renderBones = this.bonesCheckBox.isChecked();
        exportImage.renderOthers = this.othersCheckBox.isChecked();
        exportImage.linearFiltering = this.linearFilteringCheckBox.isChecked();
        int[] msaaSamples = new int[]{0, 2, 4, 8};
        exportImage.msaa = msaaSamples[this.msaaSelectBox.getSelectedIndex()];
        if (this.sizeModeSelectBox.getSelected().equals(EditorGlobals.localize("Scale"))) {
            exportImage.scale = this.scaleSlider.value;
        } else {
            exportImage.scale = 0.0f;
            exportImage.fitWidth = this.fitWidthField.getText().length() == 0 ? 0 : (int)this.fitWidthField.getValue();
            exportImage.fitHeight = this.fitHeightField.getText().length() == 0 ? 0 : (int)this.fitHeightField.getValue();
            exportImage.enlarge = this.enlargeCheckBox.isChecked();
            exportImage.pad = this.padCheckBox.isChecked();
        }
        exportImage.background = new Color(this.backgroundColor);
        exportImage.fps = this.fpsSlider.value;
        exportImage.lastFrame = this.includeLastFrameCheckBox.isChecked();
        if (this.cropCheckBox.isChecked() && this.cropWidthField.getText().length() > 0 && this.cropHeightField.getText().length() > 0) {
            exportImage.cropX = (int)this.cropXField.getValue();
            exportImage.cropY = (int)this.cropYField.getValue();
            exportImage.cropWidth = (int)this.cropWidthField.getValue();
            exportImage.cropHeight = (int)this.cropHeightField.getValue();
        }
        if (this.rangeCheckBox.isChecked() && this.rangeStartField.getText().length() > 0 && this.rangeEndField.getText().length() > 0 && this.rangeEndField.getValue() >= this.rangeStartField.getValue()) {
            exportImage.rangeStart = (int)this.rangeStartField.getValue();
            exportImage.rangeEnd = (int)this.rangeEndField.getValue();
        }
    }

    static final class ExportOutputPathSyncListener extends ChangeListener {
        private ExportImagePanel panel;

        ExportOutputPathSyncListener(ExportImagePanel exportImagePanel) {
            this.panel = exportImagePanel;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            if (!this.panel.updatingUi) {
                return;
            }
            FilePathField previousField = this.getActiveOutputField();
            this.panel.rebuildOptions();
            FilePathField activeField = this.getActiveOutputField();
            if (previousField != activeField) {
                String path = previousField.textField.getText();
                if (path.length() > 0) {
                    if (activeField == this.panel.singleFileOutputField) {
                        boolean usesBackslashes = path.contains("\\");
                        path = new FileHandle(path).parent().child(new FileHandle(path).nameWithoutExtension()).path();
                        if (usesBackslashes) {
                            path = path.replace("/", "\\");
                        }
                    } else if (activeField == this.panel.folderOutputField) {
                        boolean usesBackslashes = path.contains("\\");
                        path = new FileHandle(path).parent().path();
                        if (usesBackslashes) {
                            path = path.replace("/", "\\");
                        }
                    }
                    activeField.setPath(path);
                }
            }
            Gdx.app.postRunnable(new TrimOutputPathTask(activeField));
        }

        private FilePathField getActiveOutputField() {
            if (this.panel.fileOutputField.hasParent()) {
                return this.panel.fileOutputField;
            }
            if (this.panel.singleFileOutputField.hasParent()) {
                return this.panel.singleFileOutputField;
            }
            if (this.panel.folderOutputField.hasParent()) {
                return this.panel.folderOutputField;
            }
            return null;
        }

        static final class TrimOutputPathTask implements Runnable {
            private FilePathField outputField;

            TrimOutputPathTask(FilePathField field) {
                this.outputField = field;
            }

            @Override
            public void run() {
                FilePathField pathField = this.outputField;
                this.outputField.setPath(this.outputField.normalizePath(pathField.textField.getText()));
            }
        }
    }
}
