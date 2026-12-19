package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.GhostingPrefs;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.settings.SavePrefsTask;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.CollapsibleSection;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.viewport.GhostingFillMode;
import com.ownProject.rigflow.editor.viewport.GhostingMotionAfterChangeListener;
import com.ownProject.rigflow.editor.viewport.GhostingMotionBeforeChangeListener;
import com.ownProject.rigflow.editor.viewport.GhostingOutlineMode;

public final class DopesheetHeaderBar extends Table {
    public CheckBox beforeCheckBox;
    public CheckBox afterCheckBox;
    public CheckBox currentCheckBox;
    NumericSlider framesBeforeSlider;
    NumericSlider framesAfterSlider;
    NumericSlider framesStepSlider;
    private ColorPreviewButton framesBeforeTintColorButton;
    private ColorPreviewButton framesAfterTintColorButton;
    SelectBox<String> framesOutlineSelectBox;
    SelectBox<String> framesFillSelectBox;
    public CheckBox keyframesBeforeCheckBox;
    public CheckBox keyframesAfterCheckBox;
    NumericSlider keyframesBeforeSlider;
    NumericSlider keyframesAfterSlider;
    NumericSlider keyframesStepSlider;
    private ColorPreviewButton keyFramesBeforeTintColorButton;
    private ColorPreviewButton keyFramesAfterTintColorButton;
    SelectBox<String> keyframesOutlineSelectBox;
    SelectBox<String> keyframesFillSelectBox;
    public CheckBox motionVectorsBeforeCheckBox;
    public CheckBox motionVectorsAfterCheckBox;
    public NumericSlider motionVectorsBeforeSlider;
    public NumericSlider motionVectorsAfterSlider;
    NumericSlider motionVectorsThresholdSlider;
    private ColorPreviewButton motionVectorsBeforeTintColorButton;
    private ColorPreviewButton motionVectorsAfterTintColorButton;
    CheckBox onTopCheckBox;
    CheckBox anchorCheckBox;
    CheckBox loopCheckBox;
    NumericSlider offsetXSlider;
    NumericSlider offsetYSlider;
    private ImageButton lockToggleButton;
    private ImageButton refreshButton;
    private ImageButton selectBonesToggleButton;

    public DopesheetHeaderBar() {
        super(EditorGlobals.skin);
        this.lockToggleButton = new ImageButton(EditorGlobals.skin, "lockToggle");
        this.refreshButton = new ImageButton(EditorGlobals.skin, "refresh");
        this.selectBonesToggleButton = new ImageButton(EditorGlobals.skin, "selectBonesToggle");
        this.beforeCheckBox = new EditorCheckBox(EditorGlobals.localize("Before"));
        this.afterCheckBox = new EditorCheckBox(EditorGlobals.localize("After"));
        this.currentCheckBox = new EditorCheckBox(EditorGlobals.localize("Current"));
        this.framesBeforeSlider = new NumericSlider("framesbefore", 1.0f, 30.0f, 1.0f);
        this.framesBeforeSlider.clampToSliderMin = true;
        this.framesBeforeSlider.minValue = 1.0E-4f;
        this.framesBeforeSlider.maxValue = Integer.MAX_VALUE;
        this.framesAfterSlider = new NumericSlider("framesafter", 1.0f, 30.0f, 1.0f);
        this.framesAfterSlider.clampToSliderMin = true;
        this.framesAfterSlider.minValue = 1.0E-4f;
        this.framesAfterSlider.maxValue = Integer.MAX_VALUE;
        this.framesStepSlider = new NumericSlider("framesstep", 1.0f, 30.0f, 1.0f);
        this.framesStepSlider.clampToSliderMin = true;
        this.framesStepSlider.minValue = 1.0E-4f;
        this.framesStepSlider.maxValue = Integer.MAX_VALUE;
        this.framesBeforeTintColorButton = new ColorPreviewButton(EditorGlobals.localize("Frames Before Tint"), "default");
        this.framesAfterTintColorButton = new ColorPreviewButton(EditorGlobals.localize("Frames After Tint"), "default");
        this.framesOutlineSelectBox = new EditorSelectBox(true);
        this.framesOutlineSelectBox.setItems(EditorGlobals.localizeEnumNames(GhostingOutlineMode.values()));
        this.framesFillSelectBox = new EditorSelectBox(true);
        this.framesFillSelectBox.setItems(EditorGlobals.localizeEnumNames(GhostingFillMode.values()));
        this.keyframesBeforeCheckBox = new EditorCheckBox(EditorGlobals.localize("Before"));
        this.keyframesAfterCheckBox = new EditorCheckBox(EditorGlobals.localize("After"));
        this.keyframesBeforeSlider = new NumericSlider("keyframesbefore", 1.0f, 30.0f, 1.0f);
        this.keyframesBeforeSlider.clampToSliderMin = true;
        this.keyframesBeforeSlider.minValue = 1.0E-4f;
        this.keyframesBeforeSlider.maxValue = Integer.MAX_VALUE;
        this.keyframesAfterSlider = new NumericSlider("keyframesafter", 1.0f, 30.0f, 1.0f);
        this.keyframesAfterSlider.clampToSliderMin = true;
        this.keyframesAfterSlider.minValue = 1.0E-4f;
        this.keyframesAfterSlider.maxValue = Integer.MAX_VALUE;
        this.keyframesStepSlider = new NumericSlider("keyframesstep", 1.0f, 30.0f, 1.0f);
        this.keyframesStepSlider.clampToSliderMin = true;
        this.keyframesStepSlider.minValue = 1.0E-4f;
        this.keyframesStepSlider.maxValue = Integer.MAX_VALUE;
        this.keyFramesBeforeTintColorButton = new ColorPreviewButton(EditorGlobals.localize("Key Frames Before Tint"), "default");
        this.keyFramesAfterTintColorButton = new ColorPreviewButton(EditorGlobals.localize("Key Frames After Tint"), "default");
        this.keyframesOutlineSelectBox = new EditorSelectBox(true);
        this.keyframesOutlineSelectBox.setItems(EditorGlobals.localizeEnumNames(GhostingOutlineMode.values()));
        this.keyframesFillSelectBox = new EditorSelectBox(true);
        this.keyframesFillSelectBox.setItems(EditorGlobals.localizeEnumNames(GhostingFillMode.values()));
        this.motionVectorsBeforeCheckBox = new EditorCheckBox(EditorGlobals.localize("Before"));
        this.motionVectorsAfterCheckBox = new EditorCheckBox(EditorGlobals.localize("After"));
        this.motionVectorsBeforeSlider = new NumericSlider("motionvbefore", 1.0f, 30.0f, 1.0f);
        this.motionVectorsBeforeSlider.clampToSliderMin = true;
        this.motionVectorsBeforeSlider.minValue = 1.0E-4f;
        this.motionVectorsBeforeSlider.maxValue = Integer.MAX_VALUE;
        this.motionVectorsAfterSlider = new NumericSlider("motionvafter", 1.0f, 30.0f, 1.0f);
        this.motionVectorsAfterSlider.clampToSliderMin = true;
        this.motionVectorsAfterSlider.minValue = 1.0E-4f;
        this.motionVectorsAfterSlider.maxValue = Integer.MAX_VALUE;
        this.motionVectorsThresholdSlider = new NumericSlider("motionvthreshold", 0.0f, 100.0f, 1.0f);
        this.motionVectorsThresholdSlider.clampToSliderMin = true;
        this.motionVectorsThresholdSlider.minValue = 0.0f;
        this.motionVectorsThresholdSlider.maxValue = Integer.MAX_VALUE;
        this.motionVectorsBeforeTintColorButton = new ColorPreviewButton(EditorGlobals.localize("Motion Vectors Before Tint"), "default");
        this.motionVectorsAfterTintColorButton = new ColorPreviewButton(EditorGlobals.localize("Motion Vectors After Tint"), "default");
        this.onTopCheckBox = new EditorCheckBox(EditorGlobals.localize("On top"));
        this.loopCheckBox = new EditorCheckBox(EditorGlobals.localize("Loop"));
        this.anchorCheckBox = new EditorCheckBox(EditorGlobals.localize("Anchor"));
        this.offsetXSlider = new NumericSlider("ghostoffsetx", -100.0f, 100.0f, 0.1f, "roundLeftOpen", "noTrack");
        this.offsetXSlider.minValue = Integer.MIN_VALUE;
        this.offsetXSlider.maxValue = Integer.MAX_VALUE;
        this.offsetXSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
        this.offsetYSlider = new NumericSlider("ghostoffsety", -100.0f, 100.0f, 0.1f, "roundLeftOpen", "noTrack");
        this.offsetYSlider.minValue = Integer.MIN_VALUE;
        this.offsetYSlider.maxValue = Integer.MAX_VALUE;
        this.offsetYSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
        GhostingPrefs ghosting = EditorGlobals.prefs.ghosting;
        this.beforeCheckBox.setChecked(ghosting.showFramesBefore);
        this.afterCheckBox.setChecked(ghosting.showFramesAfter);
        this.currentCheckBox.setChecked(ghosting.showFramesCurrent);
        this.framesBeforeSlider.setValue(ghosting.framesBefore);
        this.framesAfterSlider.setValue(ghosting.framesAfter);
        this.framesStepSlider.setValue(ghosting.framesStep);
        this.framesBeforeTintColorButton.setColor(ghosting.framesBeforeTint);
        this.framesAfterTintColorButton.setColor(ghosting.framesAfterTint);
        this.framesOutlineSelectBox.setSelectedIndex(ghosting.framesOutline.ordinal());
        this.framesFillSelectBox.setSelectedIndex(ghosting.framesFill.ordinal());
        this.keyframesBeforeCheckBox.setChecked(ghosting.showKeyframesBefore);
        this.keyframesAfterCheckBox.setChecked(ghosting.showKeyframesAfter);
        this.keyframesBeforeSlider.setValue(ghosting.keyframesBefore);
        this.keyframesAfterSlider.setValue(ghosting.keyframesAfter);
        this.keyframesStepSlider.setValue(ghosting.keyframesStep);
        this.keyFramesBeforeTintColorButton.setColor(ghosting.keyframesBeforeTint);
        this.keyFramesAfterTintColorButton.setColor(ghosting.keyframesAfterTint);
        this.keyframesOutlineSelectBox.setSelectedIndex(ghosting.keyframesOutline.ordinal());
        this.keyframesFillSelectBox.setSelectedIndex(ghosting.keyframesFill.ordinal());
        this.motionVectorsBeforeCheckBox.setChecked(ghosting.showMotionVectorsBefore);
        this.motionVectorsAfterCheckBox.setChecked(ghosting.showMotionVectorsAfter);
        this.motionVectorsBeforeSlider.setValue(ghosting.motionVectorsBeforeStep);
        this.motionVectorsAfterSlider.setValue(ghosting.motionVectorsAfterStep);
        this.motionVectorsThresholdSlider.setValue(ghosting.motionVectorsThreshold);
        this.motionVectorsBeforeTintColorButton.setColor(ghosting.motionVectorsBeforeTint);
        this.motionVectorsAfterTintColorButton.setColor(ghosting.motionVectorsAfterTint);
        this.onTopCheckBox.setChecked(ghosting.onTop);
        this.loopCheckBox.setChecked(ghosting.loop);
        this.anchorCheckBox.setChecked(ghosting.anchor);
        this.offsetXSlider.setValue(ghosting.offsetX);
        this.offsetYSlider.setValue(ghosting.offsetY);
        new EditorTooltip(this.beforeCheckBox, EditorGlobals.localizeTooltip("Draws ghosts for frames before the current frame"));
        new EditorTooltip(this.afterCheckBox, EditorGlobals.localizeTooltip("Draws ghosts for frames after the current frame"));
        new EditorTooltip(this.currentCheckBox, EditorGlobals.localizeTooltip("Draws a ghost for the current frame (disable Auto Key to see the ghost)"));
        new EditorTooltip(this.framesStepSlider, EditorGlobals.localizeTooltip("Determines the number of frames to skip when drawing ghosts"));
        new EditorTooltip(this.framesBeforeTintColorButton, EditorGlobals.localizeTooltip("The color of ghosts on or before the current frame"));
        new EditorTooltip(this.framesAfterTintColorButton, EditorGlobals.localizeTooltip("The color of ghosts after the current frame"));
        new EditorTooltip(this.keyframesBeforeCheckBox, EditorGlobals.localizeTooltip("Draws ghosts for key frames before the current frame"));
        new EditorTooltip(this.keyframesAfterCheckBox, EditorGlobals.localizeTooltip("Draws ghosts for key frames after the current frame"));
        new EditorTooltip(this.keyframesStepSlider, EditorGlobals.localizeTooltip("Determines the number of frames to skip when drawing ghosts"));
        new EditorTooltip(this.keyFramesBeforeTintColorButton, EditorGlobals.localizeTooltip("The color of ghosts before the current frame"));
        new EditorTooltip(this.keyFramesAfterTintColorButton, EditorGlobals.localizeTooltip("The color of ghosts after the current frame"));
        new EditorTooltip(this.motionVectorsBeforeCheckBox, EditorGlobals.localizeTooltip("Draws arrows for mesh vertex motion before the current frame"));
        new EditorTooltip(this.motionVectorsAfterCheckBox, EditorGlobals.localizeTooltip("Draws arrows for mesh vertex motion after the current frame"));
        new EditorTooltip(this.motionVectorsThresholdSlider, EditorGlobals.localizeTooltip("Hides arrows smaller than the threshold"));
        new EditorTooltip(this.motionVectorsBeforeTintColorButton, EditorGlobals.localizeTooltip("The color of arrows before the current frame"));
        new EditorTooltip(this.motionVectorsAfterTintColorButton, EditorGlobals.localizeTooltip("The color of arrows after the current frame"));
        new EditorTooltip(this.onTopCheckBox, EditorGlobals.localizeTooltip("Draws ghosts on top of the skeleton rather than behind"));
        new EditorTooltip(this.loopCheckBox, EditorGlobals.localizeTooltip("Draws ghosts past the start/end of the animation when Repeat is enabled"));
        new EditorTooltip(this.anchorCheckBox, EditorGlobals.localizeTooltip("Draws frame ghosts at a fixed time interval"));
        new EditorTooltip(this.selectBonesToggleButton, EditorGlobals.localizeTooltip("Only show ghosting for the selection"));
        new EditorTooltip(this.lockToggleButton, EditorGlobals.localizeTooltip("Prevent ghosting items from changing to selection"));
        new EditorTooltip(this.refreshButton, EditorGlobals.localizeTooltip("Update ghosting items to selection"));
        new EditorTooltip(this.offsetXSlider, EditorGlobals.localizeTooltip("Draws each ghost offset on the X axis"));
        new EditorTooltip(this.offsetYSlider, EditorGlobals.localizeTooltip("Draws each ghost offset on the Y axis"));
        boolean hasOutlineShader = EditorGlobals.editor.outlineShader.isCompiled;
        CollapsibleSection framesSection = new CollapsibleSection(EditorGlobals.localize("Frames"));
        framesSection.setCollapsed(true, false);
        framesSection.fadeHeader = false;
        framesSection.getCell(framesSection.collapseButton).minWidth(90.0f);
        framesSection.getCell(framesSection.headerTable).left();
        framesSection.getCell(framesSection.contentTable).padTop(-3.0f);
        framesSection.headerTable.defaults().space(10.0f);
        framesSection.headerTable.add(this.beforeCheckBox);
        framesSection.headerTable.add(this.afterCheckBox);
        framesSection.headerTable.add(this.currentCheckBox);
        Table framesColorTable = new Table(EditorGlobals.skin);
        framesColorTable.defaults().space(4.0f);
        framesColorTable.add(this.framesBeforeTintColorButton).fillY();
        framesColorTable.add(this.framesAfterTintColorButton).fillY();
        if (hasOutlineShader) {
            framesColorTable.add(this.framesFillSelectBox).padRight(-7.0f);
            framesColorTable.add(this.framesOutlineSelectBox).padRight(-7.0f);
        }
        framesSection.contentTable.add(framesColorTable).left().space(5.0f).row();
        Table framesSliderTable = new Table(EditorGlobals.skin);
        framesSliderTable.defaults().space(5.0f).left();
        framesSliderTable.columnDefaults(0).right().padTop(-1.0f).padRight(-1.0f).expandX();
        framesSliderTable.add(EditorGlobals.localize("Before frames:"));
        framesSliderTable.add(this.framesBeforeSlider);
        framesSliderTable.row();
        framesSliderTable.add(EditorGlobals.localize("After frames:"));
        framesSliderTable.add(this.framesAfterSlider);
        framesSliderTable.row();
        framesSliderTable.add(EditorGlobals.localize("Frame step:"));
        framesSliderTable.add(this.framesStepSlider);
        framesSection.contentTable.add(framesSliderTable).right().padBottom(4.0f);
        Table framesGroup = new Table(EditorGlobals.skin);
        framesGroup.background(UiStyleNames.BG_CARD).pad(6.0f, 10.0f, 6.0f, 10.0f).defaults().space(5.0f).growX();
        framesGroup.add(framesSection);
        CollapsibleSection keyframesSection = new CollapsibleSection(EditorGlobals.localize("Keyframes"));
        keyframesSection.setCollapsed(true, false);
        keyframesSection.fadeHeader = false;
        keyframesSection.getCell(keyframesSection.collapseButton).minWidth(90.0f);
        keyframesSection.getCell(keyframesSection.headerTable).left();
        keyframesSection.getCell(keyframesSection.contentTable).padTop(-3.0f);
        keyframesSection.headerTable.defaults().space(10.0f);
        keyframesSection.headerTable.add(this.keyframesBeforeCheckBox);
        keyframesSection.headerTable.add(this.keyframesAfterCheckBox);
        Table keyframesColorTable = new Table(EditorGlobals.skin);
        keyframesColorTable.defaults().space(4.0f);
        keyframesColorTable.add(this.keyFramesBeforeTintColorButton).fillY();
        keyframesColorTable.add(this.keyFramesAfterTintColorButton).fillY();
        if (hasOutlineShader) {
            keyframesColorTable.add(this.keyframesFillSelectBox).padRight(-7.0f);
            keyframesColorTable.add(this.keyframesOutlineSelectBox).padRight(-7.0f);
        }
        keyframesSection.contentTable.add(keyframesColorTable).left().space(5.0f).row();
        Table keyframesSliderTable = new Table(EditorGlobals.skin);
        keyframesSliderTable.defaults().space(5.0f).left();
        keyframesSliderTable.columnDefaults(0).right().padTop(-1.0f).padRight(-1.0f).expandX();
        keyframesSliderTable.add(EditorGlobals.localize("Before frames:"));
        keyframesSliderTable.add(this.keyframesBeforeSlider);
        keyframesSliderTable.row();
        keyframesSliderTable.add(EditorGlobals.localize("After frames:"));
        keyframesSliderTable.add(this.keyframesAfterSlider);
        keyframesSliderTable.row();
        keyframesSliderTable.add(EditorGlobals.localize("Key frame step:"));
        keyframesSliderTable.add(this.keyframesStepSlider);
        keyframesSection.contentTable.add(keyframesSliderTable).right().padBottom(4.0f);
        Table keyframesGroup = new Table(EditorGlobals.skin);
        keyframesGroup.background(UiStyleNames.BG_CARD).pad(6.0f, 10.0f, 6.0f, 10.0f).defaults().space(5.0f).growX();
        keyframesGroup.add(keyframesSection);
        CollapsibleSection motionSection = new CollapsibleSection(EditorGlobals.localize("Motion Vectors"));
        motionSection.setCollapsed(true, false);
        motionSection.fadeHeader = false;
        motionSection.getCell(motionSection.collapseButton).minWidth(90.0f);
        motionSection.getCell(motionSection.headerTable).left();
        motionSection.getCell(motionSection.contentTable).padTop(-3.0f);
        motionSection.headerTable.defaults().space(10.0f);
        motionSection.headerTable.add(this.motionVectorsBeforeCheckBox);
        motionSection.headerTable.add(this.motionVectorsAfterCheckBox);
        Table motionColorTable = new Table(EditorGlobals.skin);
        motionColorTable.defaults().space(4.0f);
        motionColorTable.add(this.motionVectorsBeforeTintColorButton).fillY();
        motionColorTable.add(this.motionVectorsAfterTintColorButton).fillY();
        motionSection.contentTable.add(motionColorTable).left().space(5.0f).row();
        Table motionSliderTable = new Table(EditorGlobals.skin);
        motionSliderTable.defaults().space(5.0f).left();
        motionSliderTable.columnDefaults(0).right().padTop(-1.0f).padRight(-1.0f).expandX();
        motionSliderTable.add(EditorGlobals.localize("Before frames:"));
        motionSliderTable.add(this.motionVectorsBeforeSlider);
        motionSliderTable.row();
        motionSliderTable.add(EditorGlobals.localize("After frames:"));
        motionSliderTable.add(this.motionVectorsAfterSlider);
        motionSliderTable.row();
        motionSliderTable.add(EditorGlobals.localize("Threshold:"));
        motionSliderTable.add(this.motionVectorsThresholdSlider);
        motionSection.contentTable.add(motionSliderTable).right().padBottom(4.0f);
        Table motionGroup = new Table(EditorGlobals.skin);
        motionGroup.background(UiStyleNames.BG_CARD).pad(6.0f, 10.0f, 6.0f, 10.0f).defaults().space(5.0f).growX();
        motionGroup.add(motionSection);
        this.lockToggleButton.getImageCell().size(16.0f).padTop(2.0f);
        this.refreshButton.getImageCell().size(16.0f).padTop(2.0f);
        this.selectBonesToggleButton.getImageCell().size(16.0f).padTop(2.0f);
        Table table = new Table(EditorGlobals.skin);
        table.defaults().space(10.0f);
        table.add(this.anchorCheckBox).expandX();
        table.add(this.onTopCheckBox).expandX();
        table.add(this.loopCheckBox).expandX();
        table.defaults().size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        table.add(this.selectBonesToggleButton).space(4.0f);
        table.add(this.lockToggleButton).space(4.0f);
        table.add(this.refreshButton).space(4.0f);
        Table offsetTable = new Table(EditorGlobals.skin);
        offsetTable.defaults().space(5.0f).left();
        offsetTable.columnDefaults(0).right().padTop(-1.0f);
        offsetTable.add(EditorGlobals.localize("X offset:"));
        offsetTable.add(this.offsetXSlider);
        offsetTable.row();
        offsetTable.add(EditorGlobals.localize("Y offset:"));
        offsetTable.add(this.offsetYSlider);
        Table optionsGroup = new Table(EditorGlobals.skin);
        optionsGroup.background(UiStyleNames.BG_CARD).pad(8.0f, 10.0f, 8.0f, 10.0f).defaults().space(5.0f);
        optionsGroup.add(table).row();
        optionsGroup.add(offsetTable);
        Table scrollContent = new Table(EditorGlobals.skin);
        scrollContent.top().left().defaults().space(6.0f).fillX().uniformX();
        scrollContent.add(framesGroup).row();
        scrollContent.add(keyframesGroup).row();
        scrollContent.add(motionGroup).row();
        scrollContent.add(optionsGroup);
        ScrollPane dopesheetHeaderBarScrollPane = new ScrollPane(scrollContent, "round", scrollContent);
        dopesheetHeaderBarScrollPane.showFadeEdges = false;
        dopesheetHeaderBarScrollPane.setScrollingDisabled(true, false);
        this.background("bg-paneContent").pad(8.0f);
        this.top();
        this.add(dopesheetHeaderBarScrollPane).fill().row();
        GhostingPrefs ghostingPrefs = EditorGlobals.prefs.ghosting;
        this.addListener(new SavePrefsListener());
        this.beforeCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.showFramesBefore = beforeCheckBox.isChecked();
            }
        });
        this.afterCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.showFramesAfter = afterCheckBox.isChecked();
            }
        });
        this.currentCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.showFramesCurrent = currentCheckBox.isChecked();
            }
        });
        this.keyframesBeforeCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.showKeyframesBefore = keyframesBeforeCheckBox.isChecked();
            }
        });
        this.keyframesAfterCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.showKeyframesAfter = keyframesAfterCheckBox.isChecked();
            }
        });
        this.motionVectorsBeforeCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.showMotionVectorsBefore = motionVectorsBeforeCheckBox.isChecked();
            }
        });
        this.motionVectorsAfterCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.showMotionVectorsAfter = motionVectorsAfterCheckBox.isChecked();
            }
        });
        this.onTopCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.onTop = onTopCheckBox.isChecked();
            }
        });
        this.loopCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.loop = loopCheckBox.isChecked();
            }
        });
        this.anchorCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.anchor = anchorCheckBox.isChecked();
            }
        });
        this.offsetXSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.offsetX = offsetXSlider.value;
            }
        });
        this.offsetYSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.offsetY = offsetYSlider.value;
            }
        });
        this.framesBeforeSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.framesBefore = framesBeforeSlider.value;
            }
        });
        this.framesAfterSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.framesAfter = framesAfterSlider.value;
            }
        });
        this.framesStepSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.framesStep = framesStepSlider.value;
            }
        });
        this.keyframesBeforeSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.keyframesBefore = keyframesBeforeSlider.value;
            }
        });
        this.keyframesAfterSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.keyframesAfter = keyframesAfterSlider.value;
            }
        });
        this.keyframesStepSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.keyframesStep = keyframesStepSlider.value;
            }
        });
        this.motionVectorsBeforeSlider.addListener(new GhostingMotionBeforeChangeListener(this, ghostingPrefs));
        this.motionVectorsAfterSlider.addListener(new GhostingMotionAfterChangeListener(this, ghostingPrefs));
        this.motionVectorsThresholdSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.motionVectorsThreshold = motionVectorsThresholdSlider.value;
            }
        });
        this.framesOutlineSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.framesOutline = GhostingOutlineMode.values()[framesOutlineSelectBox.getSelectedIndex()];
            }
        });
        this.framesFillSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.framesFill = GhostingFillMode.values()[framesFillSelectBox.getSelectedIndex()];
            }
        });
        this.keyframesOutlineSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.keyframesOutline = GhostingOutlineMode.values()[keyframesOutlineSelectBox.getSelectedIndex()];
            }
        });
        this.keyframesFillSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ghostingPrefs.keyframesFill = GhostingFillMode.values()[keyframesFillSelectBox.getSelectedIndex()];
            }
        });
        this.refreshButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateGhostingSelection();
            }
        });
    }

    void updateGhostingSelection() {
        GhostingPrefs ghosting = EditorGlobals.prefs.ghosting;
        ghosting.selection.clear(1024);
        Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
        int selectedCount = EditorGlobals.actions.selected.size;
        for (int j = 0; j < selectedCount; ++j) {
            BoneModel boneModel = SelectionBox.resolveBone(selectedItems[j]);
            if (boneModel == null) continue;
            ghosting.selection.add(boneModel);
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.lockToggleButton.setDisabled(!this.selectBonesToggleButton.isChecked());
        this.refreshButton.setDisabled(!this.selectBonesToggleButton.isChecked() || !this.lockToggleButton.isChecked());
        if (this.selectBonesToggleButton.isChecked()) {
            if (!this.lockToggleButton.isChecked()) {
                this.updateGhostingSelection();
            }
        } else {
            EditorGlobals.prefs.ghosting.selection.clear(1024);
        }
        super.draw(batch, parentAlpha);
    }

    public static final class SavePrefsListener extends ChangeListener {
        private Runnable saveTask = new SavePrefsTask();

        SavePrefsListener() {
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            if (actor instanceof NumericSlider && ((NumericSlider)actor).slider.isDragging()) {
                return;
            }
            Gdx.app.postRunnable(this.saveTask);
        }
    }

    static final class ScrollPane extends EditorScrollPane {
        private Table contentTable;

        ScrollPane(Actor actor, String styleName, Table content) {
            super(actor, styleName);
            this.contentTable = content;
        }

        @Override
        public void layout() {
            super.layout();
            float scrollbarWidth = this.getScrollBarWidth();
            if (scrollbarWidth > 0.0f) {
                scrollbarWidth += 5.0f;
            }
            if (this.contentTable.getPadRight() != scrollbarWidth) {
                this.contentTable.padRight(scrollbarWidth);
                this.contentTable.invalidateHierarchy();
            }
        }
    }
}
