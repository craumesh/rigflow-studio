package com.ownProject.rigflow.editor.packer.ui;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonValue.PrettyPrintSettings;
import com.badlogic.gdx.utils.JsonWriter.OutputType;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.i18n.FontMetricsCache;
import com.ownProject.rigflow.editor.packer.PackingMode;
import com.ownProject.rigflow.editor.packer.ResamplingFilter;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;
import java.util.Locale;

public class TexturePackerSettingsDialog extends EditorDialog {
    private final boolean showCurrentProjectOption;
    private final boolean showCombineSubdirectories;
    private CheckBox powerOfTwoCheckBox;
    private CheckBox divisibleBy4CheckBox;
    private CheckBox edgePaddingCheckBox;
    private CheckBox bleedCheckBox;
    private CheckBox duplicatePaddingCheckBox;
    private CheckBox squareCheckBox;
    private CheckBox stripWhitespaceXCheckBox;
    private CheckBox stripWhitespaceYCheckBox;
    private CheckBox rotationCheckBox;
    private CheckBox aliasCheckBox;
    private CheckBox ignoreBlankImagesCheckBox;
    private CheckBox fastCheckBox;
    private CheckBox debugCheckBox;
    private CheckBox combineSubdirectoriesCheckBox;
    private CheckBox flattenPathsCheckBox;
    private CheckBox premultiplyAlphaCheckBox;
    private CheckBox useIndexesCheckBox;
    private CheckBox limitMemoryCheckBox;
    private EditorCheckBox currentProjectCheckBox;
    private NumericSlider padxSlider;
    private NumericSlider padySlider;
    private NumericSlider minwidthSlider;
    private NumericSlider minheightSlider;
    private NumericSlider maxwidthSlider;
    private NumericSlider maxheightSlider;
    private NumericSlider alphaSlider;
    private SelectBox<Texture.TextureFilter> filterMinSelectBox;
    private SelectBox<Texture.TextureFilter> filterMagSelectBox;
    private SelectBox<Texture.TextureWrap> wrapXSelectBox;
    private SelectBox<Texture.TextureWrap> wrapYSelectBox;
    private SelectBox<Pixmap.Format> pixmapFormatSelectBox;
    private SelectBox<String> packingSelectBox;
    private SelectBox<String> outputFormatSelectBox;
    private NumericSlider jpegqualitySlider;
    private ImageTextButton defaultsButton;
    private ImageTextButton saveButton;
    private ImageTextButton loadButton;
    private NumericTextField scaleField1;
    private NumericTextField scaleField2;
    private NumericTextField scaleField3;
    private NumericTextField scaleField4;
    private NumericTextField scaleField5;
    private EditorTextField suffixField1;
    private EditorTextField suffixField2;
    private EditorTextField suffixField3;
    private EditorTextField suffixField4;
    private EditorTextField suffixField5;
    private ResamplingSelectBox resampleSelectBox1;
    private ResamplingSelectBox resampleSelectBox2;
    private ResamplingSelectBox resampleSelectBox3;
    private ResamplingSelectBox resampleSelectBox4;
    private ResamplingSelectBox resampleSelectBox5;
    private EditorTextField atlasExtensionField;

    public TexturePackerSettingsDialog(boolean showCombineSubdirectories, boolean showCurrentProjectOption) {
        super(EditorGlobals.localize("Texture Packer Settings"));
        this.showCombineSubdirectories = showCombineSubdirectories;
        this.showCurrentProjectOption = showCurrentProjectOption;
        this.defaultsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Defaults"), "defaults");
        this.saveButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Save"), "save");
        this.loadButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Load"), "load");
        this.powerOfTwoCheckBox = new EditorCheckBox(EditorGlobals.localize("Power of two"));
        this.divisibleBy4CheckBox = new EditorCheckBox(EditorGlobals.localize("Divisible by 4"));
        this.edgePaddingCheckBox = new EditorCheckBox(EditorGlobals.localize("Edge padding"));
        this.bleedCheckBox = new EditorCheckBox(EditorGlobals.localize("Bleed"));
        this.duplicatePaddingCheckBox = new EditorCheckBox(EditorGlobals.localize("Duplicate padding"));
        this.rotationCheckBox = new EditorCheckBox(EditorGlobals.localize("Rotation"));
        this.squareCheckBox = new EditorCheckBox(EditorGlobals.localize("Square"));
        this.stripWhitespaceXCheckBox = new EditorCheckBox(EditorGlobals.localize("Strip whitespace X"));
        this.stripWhitespaceYCheckBox = new EditorCheckBox(EditorGlobals.localize("Strip whitespace Y"));
        this.aliasCheckBox = new EditorCheckBox(EditorGlobals.localize("Alias"));
        this.ignoreBlankImagesCheckBox = new EditorCheckBox(EditorGlobals.localize("Ignore blank images"));
        this.fastCheckBox = new EditorCheckBox(EditorGlobals.localize("Fast"));
        this.debugCheckBox = new EditorCheckBox(EditorGlobals.localize("Debug"));
        this.combineSubdirectoriesCheckBox = new EditorCheckBox(EditorGlobals.localize("Combine subdirectories"));
        this.flattenPathsCheckBox = new EditorCheckBox(EditorGlobals.localize("Flatten paths"));
        this.premultiplyAlphaCheckBox = new EditorCheckBox(EditorGlobals.localize("Premultiply alpha"));
        this.useIndexesCheckBox = new EditorCheckBox(EditorGlobals.localize("Use indexes"));
        this.limitMemoryCheckBox = new EditorCheckBox(EditorGlobals.localize("Limit memory"));
        this.currentProjectCheckBox = new EditorCheckBox(EditorGlobals.localize("Current project"));
        this.padxSlider = new NumericSlider("padx", 0.0f, 6.0f, 1.0f);
        this.padxSlider.isIntegerOnly = true;
        this.padxSlider.maxValue = Integer.MAX_VALUE;
        this.padySlider = new NumericSlider("pady", 0.0f, 6.0f, 1.0f);
        this.padySlider.isIntegerOnly = true;
        this.padySlider.maxValue = Integer.MAX_VALUE;
        this.minwidthSlider = new NumericSlider("minwidth", 16.0f, 4096.0f, 1.0f);
        this.minwidthSlider.isIntegerOnly = true;
        this.minwidthSlider.maxValue = Integer.MAX_VALUE;
        this.minheightSlider = new NumericSlider("minheight", 16.0f, 4096.0f, 1.0f);
        this.minheightSlider.isIntegerOnly = true;
        this.minheightSlider.maxValue = Integer.MAX_VALUE;
        this.maxwidthSlider = new NumericSlider("maxwidth", 16.0f, 4096.0f, 1.0f);
        this.maxwidthSlider.isIntegerOnly = true;
        this.maxwidthSlider.maxValue = Integer.MAX_VALUE;
        this.maxheightSlider = new NumericSlider("maxheight", 16.0f, 4096.0f, 1.0f);
        this.maxheightSlider.isIntegerOnly = true;
        this.maxheightSlider.maxValue = Integer.MAX_VALUE;
        this.alphaSlider = new NumericSlider("alpha", 0.0f, 255.0f, 1.0f);
        this.alphaSlider.isIntegerOnly = true;
        this.jpegqualitySlider = new NumericSlider("jpegquality", 0.1f, 1.0f, 0.1f);
        this.filterMinSelectBox = new EditorSelectBox(true);
        this.filterMinSelectBox.setItems(TextureFilter.values());
        this.filterMagSelectBox = new EditorSelectBox(true);
        this.filterMagSelectBox.setItems(TextureFilter.values());
        this.wrapXSelectBox = new EditorSelectBox(true);
        this.wrapXSelectBox.setItems(TextureWrap.values());
        this.wrapYSelectBox = new EditorSelectBox(true);
        this.wrapYSelectBox.setItems(TextureWrap.values());
        this.pixmapFormatSelectBox = new EditorSelectBox(true);
        this.pixmapFormatSelectBox.setItems(Format.values());
        this.packingSelectBox = new EditorSelectBox(true);
        this.packingSelectBox.setItems(EditorGlobals.localize("Grid"), EditorGlobals.localize("Rectangles"), EditorGlobals.localize("Polygons"));
        this.outputFormatSelectBox = new EditorSelectBox(true);
        this.outputFormatSelectBox.setItems("PNG", "JPG");
        this.scaleField1 = new NumericTextField(0.01f, "1");
        this.scaleField2 = new NumericTextField(0.01f, "");
        this.scaleField3 = new NumericTextField(0.01f, "");
        this.scaleField4 = new NumericTextField(0.01f, "");
        this.scaleField5 = new NumericTextField(0.01f, "");
        this.scaleField1.setAlignment(Align.right);
        this.scaleField2.setAlignment(Align.right);
        this.scaleField3.setAlignment(Align.right);
        this.scaleField4.setAlignment(Align.right);
        this.scaleField5.setAlignment(Align.right);
        this.scaleField1.decimals = 2;
        this.scaleField2.decimals = 2;
        this.scaleField3.decimals = 2;
        this.scaleField4.decimals = 2;
        this.scaleField5.decimals = 2;
        this.scaleField1.defaultValue = 1.0f;
        this.scaleField2.defaultValue = 1.0f;
        this.scaleField3.defaultValue = 1.0f;
        this.scaleField4.defaultValue = 1.0f;
        this.scaleField5.defaultValue = 1.0f;
        this.suffixField1 = new EditorTextField("");
        this.suffixField2 = new EditorTextField("");
        this.suffixField3 = new EditorTextField("");
        this.suffixField4 = new EditorTextField("");
        this.suffixField5 = new EditorTextField("");
        this.suffixField1.setAlignment(Align.right);
        this.suffixField2.setAlignment(Align.right);
        this.suffixField3.setAlignment(Align.right);
        this.suffixField4.setAlignment(Align.right);
        this.suffixField5.setAlignment(Align.right);
        this.resampleSelectBox1 = new ResamplingSelectBox();
        this.resampleSelectBox2 = new ResamplingSelectBox();
        this.resampleSelectBox3 = new ResamplingSelectBox();
        this.resampleSelectBox4 = new ResamplingSelectBox();
        this.resampleSelectBox5 = new ResamplingSelectBox();
        this.atlasExtensionField = new EditorTextField("");
        this.defaultsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Dialog dialog = (Dialog)(new EditorDialog(EditorGlobals.localize("Reset to Defaults")) {
                    @Override
                    public void onResult(Object result) {
                        if (!((Boolean)result)) {
                            return;
                        }
                        TexturePackerSettingsDialog.this.loadSettings(new RigflowPackerSettings());
                    }
                });
                dialog.getContentTable().padTop(1.0f);
                dialog.text(EditorGlobals.localize("Are you sure you want to reset the texture packer settings to the defaults?")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE).show(EditorGlobals.stage);
            }
        });
        this.saveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                new FileBrowseDialog(EditorGlobals.localize("Save Texture Packer Settings"), EditorGlobals.localize("Choose File"), "Texture Packer Settings", new String[]{"json"}, RecentPathType.packSettings, null, false, false, null, false) {
                    @Override
                    protected FileHandle acceptFile(FileHandle fileHandle) {
                        if (!fileHandle.path().endsWith(".json")) {
                            fileHandle = fileHandle.name().equals("pack") ? new FileHandle(fileHandle.path() + ".json") : new FileHandle(fileHandle.path() + ".pack.json");
                        }
                        Json json = EditorGlobals.createPrefsJson();
                        PrettyPrintSettings prettyPrintSettings = new PrettyPrintSettings();
                        prettyPrintSettings.outputType = OutputType.json;
                        prettyPrintSettings.singleLineColumns = 130;
                        String settingsJson = json.toJson(TexturePackerSettingsDialog.this.saveSettings(new RigflowPackerSettings()));
                        try {
                            fileHandle.writeString(json.prettyPrint(settingsJson, prettyPrintSettings), false, "UTF-8");
                        }
                        catch (Exception e) {
                            EditorGlobals.logError("Unable to write texture packer settings file: " + EditorGlobals.canonicalPath(fileHandle.file()), e);
                            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Unable to write file"), EditorGlobals.localize("Sorry, Rigflow cannot write to the chosen location.\nPlease choose a different location and try again."), this);
                            return null;
                        }
                        return fileHandle;
                    }
                };
            }
        });
        this.loadButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                new FileBrowseDialog(EditorGlobals.localize("Load Texture Packer Settings"), EditorGlobals.localize("Choose File"), "Texture Packer Settings", new String[]{"json"}, RecentPathType.packSettings, null, false, true, null, false) {
                    @Override
                    protected FileHandle acceptFile(FileHandle fileHandle) {
                        try {
                            Object packerSettings = EditorGlobals.createPrefsJson().fromJson((Class)null, fileHandle);
                            if (packerSettings instanceof ExportSettings) {
                                TexturePackerSettingsDialog.this.loadSettings((RigflowPackerSettings)packerSettings.getClass().getField("texturePacker").get(packerSettings));
                            } else if (packerSettings instanceof JsonValue && RigflowPackerSettings.isPackerSettingsJson((JsonValue)packerSettings)) {
                                RigflowPackerSettings settings = new RigflowPackerSettings();
                                EditorGlobals.createPrefsJson().readFields(settings, (JsonValue)packerSettings);
                                TexturePackerSettingsDialog.this.loadSettings(settings);
                            } else {
                                throw new RuntimeException("Unknown object type: " + packerSettings.getClass());
                            }
                            return fileHandle;
                        }
                        catch (Throwable e) {
                            EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("Please choose a texture packer settings JSON file."));
                            return null;
                        }
                    }
                };
            }
        });
        new EditorTooltip(this.saveButton, EditorGlobals.localizeTooltip("Save the texture packing settings in a pack.json file for per folder settings"));
        new EditorTooltip(this.powerOfTwoCheckBox, EditorGlobals.localizeTooltip("Output pages will have power of two dimensions"));
        new EditorTooltip(this.divisibleBy4CheckBox, EditorGlobals.localizeTooltip("Output pages will have dimensions evenly divisble by 4"));
        new EditorTooltip(this.edgePaddingCheckBox, EditorGlobals.localizeTooltip("Half of the paddingX and paddingY will be used around the edges of the page"));
        new EditorTooltip(this.duplicatePaddingCheckBox, EditorGlobals.localizeTooltip("Padding between packed images is filled with pixels from the neighboring images to prevent filtering artifacts"));
        new EditorTooltip(this.bleedCheckBox, EditorGlobals.localizeTooltip("Transparent pixels are filled with neighboring colors to prevent filtering artifacts"));
        new EditorTooltip(this.rotationCheckBox, EditorGlobals.localizeTooltip("More efficient packing is done by rotating some images by 90 degrees"));
        new EditorTooltip(this.squareCheckBox, EditorGlobals.localizeTooltip("Output pages will be square"));
        new EditorTooltip(this.stripWhitespaceXCheckBox, EditorGlobals.localizeTooltip("Blank pixels on the left and right edges of input images will be removed"));
        new EditorTooltip(this.stripWhitespaceYCheckBox, EditorGlobals.localizeTooltip("Blank pixels on the top and bottom edges of input images will be removed"));
        new EditorTooltip(this.aliasCheckBox, EditorGlobals.localizeTooltip("Images that are pixel for pixel the same will only be packed once"));
        new EditorTooltip(this.ignoreBlankImagesCheckBox, EditorGlobals.localizeTooltip("Regions won't be added for completely blank images"));
        new EditorTooltip(this.fastCheckBox, EditorGlobals.localizeTooltip("Packing will not be as efficient but will complete much faster"));
        new EditorTooltip(this.debugCheckBox, EditorGlobals.localize("Lines are drawn on the output pages to show the packed image bounds and console output is shown after packing"));
        new EditorTooltip(this.combineSubdirectoriesCheckBox, EditorGlobals.localize("All subdirectories are packed as if they were in the same folder. Any pack.json files in the subdirectories are ignored"));
        new EditorTooltip(this.flattenPathsCheckBox, EditorGlobals.localizeTooltip("Only image file names are used in the atlas, any subfolder paths are not used"));
        new EditorTooltip(this.premultiplyAlphaCheckBox, EditorGlobals.localizeTooltip("The RGB channels will be multiplied by the alpha channel"));
        new EditorTooltip(this.useIndexesCheckBox, EditorGlobals.localize("When checked, image names are stripped of any index suffix (underscore followed by a number) and the index is stored in the atlas"));
        new EditorTooltip(this.limitMemoryCheckBox, EditorGlobals.localize("When unchecked, all images will be loaded to memory at the same time to increase packing speed. Rigflow may crash if not enough memory is available"));
        new EditorTooltip(this.currentProjectCheckBox, EditorGlobals.localizeTooltip("When checked, mesh UVs for mesh image files in the current project are used to strip whitespace"));
        new EditorTooltip(this.padxSlider, EditorGlobals.localizeTooltip("The number of pixels between packed images on the x-axis"));
        new EditorTooltip(this.padySlider, EditorGlobals.localizeTooltip("The number of pixels between packed images on the y-axis"));
        new EditorTooltip(this.minwidthSlider, EditorGlobals.localizeTooltip("The minimum width of output pages"));
        new EditorTooltip(this.minheightSlider, EditorGlobals.localizeTooltip("The minimum height of output pages"));
        new EditorTooltip(this.maxwidthSlider, EditorGlobals.localizeTooltip("The maximum width of output pages"));
        new EditorTooltip(this.maxheightSlider, EditorGlobals.localizeTooltip("The maximum height of output pages"));
        new EditorTooltip(this.alphaSlider, EditorGlobals.localizeTooltip("Alpha values below this are treated as zero when whitespace is stripped"));
        new EditorTooltip(this.filterMinSelectBox, EditorGlobals.localizeTooltip("The minification filter for the texture"));
        new EditorTooltip(this.filterMagSelectBox, EditorGlobals.localizeTooltip("The magnification filter for the texture"));
        new EditorTooltip(this.wrapXSelectBox, EditorGlobals.localizeTooltip("The wrap setting in the x direction for the texture"));
        new EditorTooltip(this.wrapYSelectBox, EditorGlobals.localizeTooltip("The wrap setting in the y direction for the texture"));
        new EditorTooltip(this.pixmapFormatSelectBox, EditorGlobals.localizeTooltip("The format the texture will use in-memory"));
        new EditorTooltip(this.packingSelectBox, EditorGlobals.localizeTooltip("Pack images using a uniform grid, rectangles, or polygons"));
        new EditorTooltip(this.scaleField1, EditorGlobals.localizeTooltip("Scales images before packing and allows packing at multiple scales"));
        new EditorTooltip(this.scaleField2, EditorGlobals.localizeTooltip("Scales images before packing and allows packing at multiple scales"));
        new EditorTooltip(this.scaleField3, EditorGlobals.localizeTooltip("Scales images before packing and allows packing at multiple scales"));
        new EditorTooltip(this.scaleField4, EditorGlobals.localizeTooltip("Scales images before packing and allows packing at multiple scales"));
        new EditorTooltip(this.scaleField5, EditorGlobals.localizeTooltip("Scales images before packing and allows packing at multiple scales"));
        new EditorTooltip(this.suffixField1, EditorGlobals.localizeTooltip("The output file suffix to use instead of a subfolder for each scale"));
        new EditorTooltip(this.suffixField2, EditorGlobals.localizeTooltip("The output file suffix to use instead of a subfolder for each scale"));
        new EditorTooltip(this.suffixField3, EditorGlobals.localizeTooltip("The output file suffix to use instead of a subfolder for each scale"));
        new EditorTooltip(this.suffixField4, EditorGlobals.localizeTooltip("The output file suffix to use instead of a subfolder for each scale"));
        new EditorTooltip(this.suffixField5, EditorGlobals.localizeTooltip("The output file suffix to use instead of a subfolder for each scale"));
        new EditorTooltip(this.atlasExtensionField, EditorGlobals.localizeTooltip("The atlas file extension"));
        this.loadSettings(EditorGlobals.prefs.texturePacker);
        this.rebuildLayout();
        Table fileButtons = EditorGlobals.rowTable(6);
        fileButtons.add(this.saveButton).uniform().fill();
        fileButtons.add(this.loadButton).uniform().fill();
        this.getButtonTable().add(fileButtons).uniform(false, false);
        this.getButtonTable().add(this.defaultsButton).uniform(false, false);
        this.getButtonTable().add().expandX().uniform(false, false);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        EventListener eventListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                rebuildLayout();
            }
        });
        this.outputFormatSelectBox.addListener(eventListener);
    }

    final void rebuildLayout() {
        Table regionsTable = new Table(EditorGlobals.skin);
        regionsTable.defaults().space(5.0f);
        regionsTable.add(EditorGlobals.rowTable(10, this.stripWhitespaceXCheckBox, this.stripWhitespaceYCheckBox)).colspan(2).row();
        regionsTable.add(EditorGlobals.rowTable(10, this.rotationCheckBox, this.aliasCheckBox, this.ignoreBlankImagesCheckBox)).colspan(2).row();
        regionsTable.add(EditorGlobals.localize("Alpha threshold:")).right();
        regionsTable.add(this.alphaSlider).minWidth(Value.prefWidth).left();
        Table paddingTable = new Table(EditorGlobals.skin);
        paddingTable.defaults().space(5.0f).left();
        paddingTable.columnDefaults(0).right();
        paddingTable.add(EditorGlobals.localize("Padding X:"));
        paddingTable.add(this.padxSlider).minWidth(Value.prefWidth).row();
        paddingTable.add(EditorGlobals.localize("Padding Y:"));
        paddingTable.add(this.padySlider).minWidth(Value.prefWidth).row();
        paddingTable.add(EditorGlobals.rowTable(10, this.edgePaddingCheckBox, this.duplicatePaddingCheckBox)).center().colspan(2).row();
        Table pagesTable = new Table(EditorGlobals.skin);
        pagesTable.defaults().space(5.0f).left();
        pagesTable.columnDefaults(0).right();
        pagesTable.columnDefaults(1).expandX();
        pagesTable.add(EditorGlobals.localize("Min width:"));
        pagesTable.add(this.minwidthSlider).row();
        pagesTable.add(EditorGlobals.localize("Min height:"));
        pagesTable.add(this.minheightSlider).row();
        pagesTable.add(EditorGlobals.localize("Max width:"));
        pagesTable.add(this.maxwidthSlider).row();
        pagesTable.add(EditorGlobals.localize("Max height:"));
        pagesTable.add(this.maxheightSlider).row();
        Table outputTable = EditorGlobals.rowTable(10, this.powerOfTwoCheckBox, this.divisibleBy4CheckBox, this.squareCheckBox);
        ButtonGroup buttonGroup = new EditorButtonGroup(this.powerOfTwoCheckBox, this.divisibleBy4CheckBox);
        buttonGroup.setMinCheckCount(0);
        Table pagesSection = EditorGlobals.rowTable(5);
        pagesSection.add(pagesTable).row();
        pagesSection.add(outputTable);
        Table runtimeTable = new Table(EditorGlobals.skin);
        runtimeTable.defaults().space(5.0f).left();
        runtimeTable.columnDefaults(0).right();
        runtimeTable.add(EditorGlobals.localize("Filter min:"));
        runtimeTable.add(this.filterMinSelectBox).row();
        runtimeTable.add(EditorGlobals.localize("Filter mag:"));
        runtimeTable.add(this.filterMagSelectBox).row();
        runtimeTable.add(EditorGlobals.localize("Wrap X:"));
        runtimeTable.add(this.wrapXSelectBox).row();
        runtimeTable.add(EditorGlobals.localize("Wrap Y:"));
        runtimeTable.add(this.wrapYSelectBox).row();
        runtimeTable.add(EditorGlobals.localize("Format:"));
        runtimeTable.add(this.pixmapFormatSelectBox).row();
        outputTable = new Table(EditorGlobals.skin);
        outputTable.defaults().space(5.0f).left();
        outputTable.columnDefaults(0).right();
        outputTable.add(EditorGlobals.localize("Format:"));
        outputTable.add(this.outputFormatSelectBox);
        outputTable.add(EditorGlobals.localize("Packing:"));
        outputTable.add(this.packingSelectBox).expandX().row();
        int colspan = 3;
        if (this.outputFormatSelectBox.getSelection().first().equals("PNG")) {
            Table pngOptionsRow = new Table().left();
            pngOptionsRow.defaults().space(10.0f);
            pngOptionsRow.add(this.premultiplyAlphaCheckBox);
            pngOptionsRow.add(this.bleedCheckBox);
            EditorButtonGroup<Button> editorButtonGroup = new EditorButtonGroup<>(this.premultiplyAlphaCheckBox, this.bleedCheckBox);
            editorButtonGroup.setMinCheckCount(0);
            outputTable.add(pngOptionsRow).colspan(4).padBottom(2.0f).row();
            colspan = 4;
        } else {
            outputTable.add(EditorGlobals.localize("Quality:"));
            outputTable.add(this.jpegqualitySlider).colspan(3).row();
        }
        float fieldWidth = FontMetricsCache.getNumberFieldWidth(4, this.scaleField1);
        outputTable.add(EditorGlobals.localize("Scale:"));
        Table scaleTable = new Table();
        scaleTable.defaults().width(fieldWidth).space(5.0f);
        scaleTable.add(this.scaleField1, this.scaleField2, this.scaleField3, this.scaleField4, this.scaleField5);
        outputTable.add(scaleTable).colspan(colspan).row();
        outputTable.add(EditorGlobals.localize("Suffix:"));
        Table suffixTable = new Table();
        suffixTable.defaults().width(fieldWidth).space(5.0f);
        suffixTable.add(this.suffixField1, this.suffixField2, this.suffixField3, this.suffixField4, this.suffixField5);
        outputTable.add(suffixTable).colspan(colspan).row();
        outputTable.add(EditorGlobals.localize("Resample:"));
        Table resampleTable = new Table();
        resampleTable.defaults().width(fieldWidth + 7.0f).space(5.0f).padRight(-7.0f);
        resampleTable.add(this.resampleSelectBox1, this.resampleSelectBox2, this.resampleSelectBox3, this.resampleSelectBox4, this.resampleSelectBox5);
        outputTable.add(resampleTable).colspan(colspan).row();
        Table optionsTable = new Table(EditorGlobals.skin);
        optionsTable.defaults().space(5.0f);
        optionsTable.add(EditorGlobals.localize("Atlas extension:")).right();
        optionsTable.add(this.atlasExtensionField).left().width(EditorGlobals.scaleCeil(65.0f)).row();
        if (this.showCombineSubdirectories) {
            optionsTable.add(EditorGlobals.rowTable(10, this.combineSubdirectoriesCheckBox, this.flattenPathsCheckBox)).colspan(2).row();
        } else {
            optionsTable.add(EditorGlobals.rowTable(10, this.flattenPathsCheckBox)).colspan(2).row();
        }
        optionsTable.add(EditorGlobals.rowTable(10, this.useIndexesCheckBox, this.debugCheckBox)).colspan(2).row();
        optionsTable.add(EditorGlobals.rowTable(10, this.fastCheckBox, this.limitMemoryCheckBox)).colspan(2).row();
        if (this.showCurrentProjectOption) {
            optionsTable.add(this.currentProjectCheckBox).colspan(2).row();
        }
        Table content = this.getContentTable();
        content.clear();
        content.padTop(1.0f).padBottom(9.0f).defaults().fill().space(2.0f);
        content.add(this.createSectionTable(EditorGlobals.localize("Regions"), regionsTable));
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).pad(8.0f, 7.0f, -1.0f, 7.0f).width(1.0f).fillY();
        content.add(this.createSectionTable(EditorGlobals.localize("Region Padding"), paddingTable));
        content.row();
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz"))).pad(6.0f, 1.0f, 0.0f, 1.0f).height(1.0f).fillX();
        content.add();
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz"))).pad(6.0f, 1.0f, 0.0f, 1.0f).height(1.0f).fillX();
        content.row();
        content.add(this.createSectionTable(EditorGlobals.localize("Pages"), pagesSection));
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).pad(4.0f, 7.0f, -1.0f, 7.0f).width(1.0f).fillY();
        content.add(this.createSectionTable(EditorGlobals.localize("Runtime"), runtimeTable));
        content.row();
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz"))).pad(6.0f, 1.0f, 0.0f, 1.0f).height(1.0f).fillX();
        content.add();
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz"))).pad(6.0f, 1.0f, 0.0f, 1.0f).height(1.0f).fillX();
        content.row();
        content.add(this.createSectionTable(EditorGlobals.localize("Output"), outputTable));
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).pad(4.0f, 7.0f, -1.0f, 7.0f).width(1.0f).fillY();
        content.add(this.createSectionTable(EditorGlobals.localize("Options"), optionsTable));
    }

    private Table createSectionTable(String title, Table body) {
        Table section = new Table(EditorGlobals.skin);
        section.defaults().space(5.0f);
        section.add(title, "title").left().row();
        section.add(body).expand().top();
        return section;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        this.saveSettings(EditorGlobals.prefs.texturePacker);
        EditorGlobals.prefs.save();
    }

    private float parseScaleField(TextField field) {
        try {
            float parsed = Float.parseFloat(field.getText());
            if (parsed < 0.0f) {
                return 0.0f;
            }
            return parsed;
        }
        catch (NumberFormatException e) {
            return 0.0f;
        }
    }

    final void loadSettings(RigflowPackerSettings settings) {
        this.powerOfTwoCheckBox.setChecked(settings.pot);
        this.divisibleBy4CheckBox.setChecked(settings.multipleOfFour);
        this.padxSlider.setValue(settings.paddingX);
        this.padySlider.setValue(settings.paddingY);
        this.edgePaddingCheckBox.setChecked(settings.edgePadding);
        this.duplicatePaddingCheckBox.setChecked(settings.duplicatePadding);
        this.bleedCheckBox.setChecked(settings.bleed);
        this.rotationCheckBox.setChecked(settings.rotation);
        this.minwidthSlider.setValue(settings.minWidth);
        this.minheightSlider.setValue(settings.minHeight);
        this.maxwidthSlider.setValue(settings.maxWidth);
        this.maxheightSlider.setValue(settings.maxHeight);
        this.squareCheckBox.setChecked(settings.square);
        this.stripWhitespaceXCheckBox.setChecked(settings.stripWhitespaceX);
        this.stripWhitespaceYCheckBox.setChecked(settings.stripWhitespaceY);
        this.alphaSlider.setValue(settings.alphaThreshold);
        this.filterMinSelectBox.setSelected(settings.filterMin);
        this.filterMagSelectBox.setSelected(settings.filterMag);
        this.wrapXSelectBox.setSelected(settings.wrapX);
        this.wrapYSelectBox.setSelected(settings.wrapY);
        this.pixmapFormatSelectBox.setSelected(settings.format);
        this.packingSelectBox.setSelectedIndex(settings.packing.ordinal());
        this.aliasCheckBox.setChecked(settings.alias);
        this.outputFormatSelectBox.setSelected(settings.outputFormat.toString().toUpperCase(Locale.ROOT));
        this.jpegqualitySlider.setValue(settings.jpegQuality);
        this.ignoreBlankImagesCheckBox.setChecked(settings.ignoreBlankImages);
        this.fastCheckBox.setChecked(settings.fast);
        this.debugCheckBox.setChecked(settings.debug);
        this.combineSubdirectoriesCheckBox.setChecked(settings.combineSubdirectories);
        this.flattenPathsCheckBox.setChecked(settings.flattenPaths);
        this.premultiplyAlphaCheckBox.setChecked(settings.premultiplyAlpha);
        this.useIndexesCheckBox.setChecked(settings.useIndexes);
        this.limitMemoryCheckBox.setChecked(settings.limitMemory);
        this.currentProjectCheckBox.setChecked(settings.currentProject);
        this.scaleField1.setText(settings.scale.length > 0 ? Float.toString(settings.scale[0]) : "1");
        this.scaleField2.setText(settings.scale.length > 1 ? Float.toString(settings.scale[1]) : "");
        this.scaleField3.setText(settings.scale.length > 2 ? Float.toString(settings.scale[2]) : "");
        this.scaleField4.setText(settings.scale.length > 3 ? Float.toString(settings.scale[3]) : "");
        this.scaleField5.setText(settings.scale.length > 4 ? Float.toString(settings.scale[4]) : "");
        this.suffixField1.setText(settings.scaleSuffix.length > 0 ? settings.scaleSuffix[0] : "");
        this.suffixField2.setText(settings.scaleSuffix.length > 1 ? settings.scaleSuffix[1] : "");
        this.suffixField3.setText(settings.scaleSuffix.length > 2 ? settings.scaleSuffix[2] : "");
        this.suffixField4.setText(settings.scaleSuffix.length > 3 ? settings.scaleSuffix[3] : "");
        this.suffixField5.setText(settings.scaleSuffix.length > 4 ? settings.scaleSuffix[4] : "");
        this.resampleSelectBox1.setSelected((settings.scaleResampling.length > 0 ? settings.scaleResampling[0] : ResamplingFilter.bicubic));
        this.resampleSelectBox2.setSelected((settings.scaleResampling.length > 1 ? settings.scaleResampling[1] : ResamplingFilter.bicubic));
        this.resampleSelectBox3.setSelected((settings.scaleResampling.length > 2 ? settings.scaleResampling[2] : ResamplingFilter.bicubic));
        this.resampleSelectBox4.setSelected((settings.scaleResampling.length > 3 ? settings.scaleResampling[3] : ResamplingFilter.bicubic));
        this.resampleSelectBox5.setSelected((settings.scaleResampling.length > 4 ? settings.scaleResampling[4] : ResamplingFilter.bicubic));
        if (settings.atlasExtension.equals(".png")) {
            settings.atlasExtension = ".atlas";
        }
        this.atlasExtensionField.setText(settings.atlasExtension);
    }

    final RigflowPackerSettings saveSettings(RigflowPackerSettings settings) {
        settings.pot = this.powerOfTwoCheckBox.isChecked();
        settings.multipleOfFour = this.divisibleBy4CheckBox.isChecked();
        settings.paddingX = (int)this.padxSlider.value;
        settings.paddingY = (int)this.padySlider.value;
        settings.edgePadding = this.edgePaddingCheckBox.isChecked();
        settings.duplicatePadding = this.duplicatePaddingCheckBox.isChecked();
        settings.bleed = this.bleedCheckBox.isChecked();
        settings.rotation = this.rotationCheckBox.isChecked();
        settings.minWidth = (int)this.minwidthSlider.value;
        settings.minHeight = (int)this.minheightSlider.value;
        settings.maxWidth = (int)this.maxwidthSlider.value;
        settings.maxHeight = (int)this.maxheightSlider.value;
        settings.square = this.squareCheckBox.isChecked();
        settings.stripWhitespaceX = this.stripWhitespaceXCheckBox.isChecked();
        settings.stripWhitespaceY = this.stripWhitespaceYCheckBox.isChecked();
        settings.alphaThreshold = (int)this.alphaSlider.value;
        settings.filterMin = this.filterMinSelectBox.getSelection().first();
        settings.filterMag = this.filterMagSelectBox.getSelection().first();
        settings.wrapX = this.wrapXSelectBox.getSelection().first();
        settings.wrapY = this.wrapYSelectBox.getSelection().first();
        settings.format = this.pixmapFormatSelectBox.getSelection().first();
        settings.packing = PackingMode.values[this.packingSelectBox.getSelectedIndex()];
        settings.alias = this.aliasCheckBox.isChecked();
        settings.outputFormat = this.outputFormatSelectBox.getSelection().first().toLowerCase(Locale.ROOT);
        settings.jpegQuality = this.jpegqualitySlider.value;
        settings.ignoreBlankImages = this.ignoreBlankImagesCheckBox.isChecked();
        settings.fast = this.fastCheckBox.isChecked();
        settings.debug = this.debugCheckBox.isChecked();
        settings.combineSubdirectories = this.combineSubdirectoriesCheckBox.hasParent() && this.combineSubdirectoriesCheckBox.isChecked();
        settings.flattenPaths = this.flattenPathsCheckBox.isChecked();
        settings.premultiplyAlpha = this.premultiplyAlphaCheckBox.isChecked();
        settings.useIndexes = this.useIndexesCheckBox.isChecked();
        settings.limitMemory = this.limitMemoryCheckBox.isChecked();
        settings.currentProject = !this.currentProjectCheckBox.hasParent() || this.currentProjectCheckBox.isChecked();
        FloatArray scales = new FloatArray();
        scales.add(this.parseScaleField(this.scaleField1));
        scales.add(this.parseScaleField(this.scaleField2));
        scales.add(this.parseScaleField(this.scaleField3));
        scales.add(this.parseScaleField(this.scaleField4));
        scales.add(this.parseScaleField(this.scaleField5));
        Array<String> suffixes = new Array<>(String.class);
        suffixes.add(this.suffixField1.getText());
        suffixes.add(this.suffixField2.getText());
        suffixes.add(this.suffixField3.getText());
        suffixes.add(this.suffixField4.getText());
        suffixes.add(this.suffixField5.getText());
        Array resamplings = new Array(ResamplingFilter[]::new);
        resamplings.add(this.resampleSelectBox1.getSelection().first());
        resamplings.add(this.resampleSelectBox2.getSelection().first());
        resamplings.add(this.resampleSelectBox3.getSelection().first());
        resamplings.add(this.resampleSelectBox4.getSelection().first());
        resamplings.add(this.resampleSelectBox5.getSelection().first());
        settings.scale = scales.toArray();
        settings.scaleSuffix = suffixes.toArray(String[]::new);
        settings.scaleResampling = (ResamplingFilter[])resamplings.toArray(ResamplingFilter[]::new);
        settings.removeEmptyScales();
        settings.atlasExtension = this.atlasExtensionField.getText();
        return settings;
    }
}

