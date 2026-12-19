package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.viewport.BoneLabelWidget;

public abstract class IkConstraintPropertyPanel extends PropertyPanelBase {
    final boolean isSingleBone;
    final boolean isTwoBone;
    private PropertyGroupBox bonesGroupBox = new PropertyGroupBox();
    NumericSlider ikmixSlider;
    NumericSlider iksoftSlider;
    CheckBox positiveCheckBox;
    CheckBox uniformCheckBox;
    CheckBox compressCheckBox;
    CheckBox stretchCheckBox;
    BoneLabelWidget parentBoneLabel;
    BoneLabelWidget childBoneLabel;
    BoneLabelWidget targetBoneLabel;
    public ImageButton editButton;
    public ImageButton editChildButton;
    public ImageButton addChildButton;
    public ImageButton editTargetButton;
    ImageButton skinRemoveButton;

    public IkConstraintPropertyPanel(boolean singleBone, boolean twoBone, boolean showBones) {
        this.isSingleBone = singleBone;
        this.isTwoBone = twoBone;
        this.parentBoneLabel = new BoneLabelWidget(false);
        this.childBoneLabel = new BoneLabelWidget(false);
        this.targetBoneLabel = new BoneLabelWidget(false);
        this.editButton = EditorGlobals.createToggleImageButton("edit", "hoverToggle");
        this.editChildButton = EditorGlobals.createToggleImageButton("edit", "hoverToggle");
        this.addChildButton = EditorGlobals.applyToggleIcons(new ImageButton(EditorGlobals.skin, "blank") {
            @Override
            public Actor hit(float x, float y, boolean touchable) {
                return x >= 3.0f && x < this.getWidth() && y >= 0.0f && y < this.getHeight() ? this : null;
            }
        }, "clear");
        this.editTargetButton = EditorGlobals.createToggleImageButton("edit", "hoverToggle");
        this.skinRemoveButton = EditorGlobals.createImageButton("skinRemove", UiStyleNames.BTN_GHOST_ACTION);
        this.skinRemoveButton.pad(0.0f);
        this.ikmixSlider = new NumericSlider("ikmix", 0.0f, 100.0f, 0.1f, "blank", "noTrackRoundFill");
        this.ikmixSlider.bgSeparatorVertDrawable = null;
        this.ikmixSlider.addViewportHighlightListener();
        this.iksoftSlider = new NumericSlider("iksoft", 0.0f, 150.0f, 0.1f, "blank", "noTrackRoundFill");
        this.iksoftSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
        this.iksoftSlider.maxValue = 9999.0f;
        this.iksoftSlider.bgSeparatorVertDrawable = null;
        this.positiveCheckBox = new EditorCheckBox(EditorGlobals.localize("Positive"));
        Cell<Label> positiveCell = (Cell)this.positiveCheckBox.getLabelCell().fillX().minWidth(0.0f);
        positiveCell.getActor().setEllipsis(true);
        this.uniformCheckBox = new EditorCheckBox(EditorGlobals.localize("Uniform"));
        Cell<Label> uniformCell = (Cell)this.uniformCheckBox.getLabelCell().fillX().minWidth(0.0f);
        uniformCell.getActor().setEllipsis(true);
        this.compressCheckBox = new EditorCheckBox(EditorGlobals.localize("Compress"));
        Cell<Label> compressCell = (Cell)this.compressCheckBox.getLabelCell().fillX().minWidth(0.0f);
        compressCell.getActor().setEllipsis(true);
        this.stretchCheckBox = new EditorCheckBox(EditorGlobals.localize("Stretch"));
        Cell<Label> stretchCell = this.stretchCheckBox.getLabelCell().fillX().minWidth(0.0f);
        stretchCell.getActor().setEllipsis(true);
        if (showBones) {
            Table parentTable = new Table();
            parentTable.add(this.parentBoneLabel).fill().height(EditorGlobals.buttonHeight + 2.0f);
            parentTable.add(new OverlayStack(this.editButton)).expandX().left().height(EditorGlobals.buttonHeight).padRight(2.0f);
            Table table = new Table();
            table.add(this.childBoneLabel).fill().height(EditorGlobals.buttonHeight + 2.0f);
            if (singleBone) {
                table.add(new OverlayStack(this.editChildButton)).height(EditorGlobals.buttonHeight).expandX().left().padLeft(-2.0f).padRight(2.0f);
            } else {
                table.add(new OverlayStack(this.editChildButton)).height(EditorGlobals.buttonHeight);
                table.add(new OverlayStack(this.addChildButton)).height(EditorGlobals.buttonHeight).expandX().left().padLeft(-4.0f).padRight(2.0f);
            }
            Table targetTable = new Table();
            targetTable.add(this.targetBoneLabel).fill().height(EditorGlobals.buttonHeight + 2.0f);
            targetTable.add(new OverlayStack(this.editTargetButton)).expandX().left().height(EditorGlobals.buttonHeight).padRight(2.0f);
            this.bonesGroupBox.addLabelRow(EditorGlobals.localize("Parent"), parentTable).pad(0.0f);
            this.bonesGroupBox.addLabelRow(EditorGlobals.localize("Child"), table).pad(0.0f);
            this.bonesGroupBox.addLabelRow(EditorGlobals.localize("Target"), targetTable).pad(0.0f);
        }
        Actor[] actors;
        if (singleBone && twoBone) {
            actors = new Actor[]{new OverlayStack(this.positiveCheckBox), new OverlayStack(this.compressCheckBox), new OverlayStack(this.stretchCheckBox), new OverlayStack(this.uniformCheckBox)};
        } else if (singleBone) {
            actors = new Actor[]{new OverlayStack(this.compressCheckBox), new OverlayStack(this.stretchCheckBox), new OverlayStack(this.uniformCheckBox)};
        } else {
            actors = new Actor[]{new OverlayStack(this.positiveCheckBox), new OverlayStack(this.stretchCheckBox)};
        }
        PropertyGroupHeader header = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.bonesGroupBox.addRow(false, header, actors);
        if (twoBone || !singleBone) {
            actors = new Actor[]{new OverlayStack(this.iksoftSlider)};
            header = new PropertyGroupHeader("icon-ikSoftness", EditorGlobals.localize("Softness"));
            this.bonesGroupBox.addRow(false, header, actors);
        }
        actors = new Actor[]{new OverlayStack(this.ikmixSlider)};
        header = new PropertyGroupHeader("icon-ikMix", EditorGlobals.localize("Mix"));
        this.bonesGroupBox.addRow(true, header, actors);
        this.contentTable.add(this.bonesGroupBox).expandX().fillX().padLeft(-2.0f);
        new EditorTooltip(this.ikmixSlider, EditorGlobals.localizeTooltip("The percentage of influence the constraint has on the FK pose"));
        new EditorTooltip(this.iksoftSlider, EditorGlobals.localizeTooltip("The distance from the maximum reach of the bones where rotation will slow"));
        new EditorTooltip(this.parentBoneLabel, EditorGlobals.localizeTooltip("Select the parent bone the IK constraint manipulates"));
        new EditorTooltip(this.childBoneLabel, EditorGlobals.localizeTooltip("Select the child bone the IK constraint manipulates"));
        new EditorTooltip(this.targetBoneLabel, EditorGlobals.localizeTooltip("Select the bone that is the constraint's target"));
        new EditorTooltip(this.positiveCheckBox, EditorGlobals.localizeTooltip("The direction the child bone is allowed to bend"));
        new EditorTooltip(this.uniformCheckBox, EditorGlobals.localizeTooltip("The bone is scaled on both the X and Y axes"));
        new EditorTooltip(this.compressCheckBox, EditorGlobals.localizeTooltip("The bone is scaled to reach the target when it is too close"));
        new EditorTooltip(this.stretchCheckBox, EditorGlobals.localizeTooltip("Bones are scaled to reach the target when it is out of range"));
        new EditorTooltip(this.skinRemoveButton, EditorGlobals.localizeTooltip("Remove the constraint from the skin"));
    }
}

