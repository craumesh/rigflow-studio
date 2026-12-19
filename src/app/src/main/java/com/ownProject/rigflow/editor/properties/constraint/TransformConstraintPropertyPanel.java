package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.ui.color.ColorPickerButton;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.viewport.BoneLabelWidget;

public abstract class TransformConstraintPropertyPanel extends PropertyPanelBase {
    private PropertyGroupBox bonesGroupBox = new PropertyGroupBox();
    ColorPickerButton bonesButton;
    BoneLabelWidget constrainedBonesLabel;
    BoneLabelWidget targetBoneLabel;
    CheckBox localCheckBox;
    CheckBox relativeCheckBox;
    Container<Actor> bonesContainer = new Container().fill().minWidth(0.0f);
    public ImageButton editButton;
    public ImageButton editTargetButton;
    ImageButton skinRemoveButton;

    public TransformConstraintPropertyPanel() {
        this.bonesButton = new ColorPickerButton(true);
        this.constrainedBonesLabel = new BoneLabelWidget(false);
        this.targetBoneLabel = new BoneLabelWidget(false);
        this.skinRemoveButton = EditorGlobals.createImageButton("skinRemove", UiStyleNames.BTN_GHOST_ACTION);
        this.skinRemoveButton.pad(0.0f);
        this.localCheckBox = new EditorCheckBox(EditorGlobals.localize("Local"));
        Cell<Label> localLabelCell = (Cell)this.localCheckBox.getLabelCell().fillX().minWidth(0.0f);
        localLabelCell.getActor().setEllipsis(true);
        this.relativeCheckBox = new EditorCheckBox(EditorGlobals.localize("Relative"));
        Cell<Label> relativeLabelCell = (Cell)this.relativeCheckBox.getLabelCell().fillX().minWidth(0.0f);
        relativeLabelCell.getActor().setEllipsis(true);
        this.editButton = EditorGlobals.createToggleImageButton("edit", "hoverToggle");
        this.editTargetButton = EditorGlobals.createToggleImageButton("edit", "hoverToggle");
        Table bonesTable = new Table();
        bonesTable.add(this.bonesContainer).fill().height(EditorGlobals.buttonHeight + 2.0f);
        bonesTable.add(new OverlayStack(this.editButton)).expandX().left().height(EditorGlobals.buttonHeight).padRight(2.0f);
        Table targetTable = new Table();
        targetTable.add(this.targetBoneLabel).fill().height(EditorGlobals.buttonHeight + 2.0f);
        targetTable.add(new OverlayStack(this.editTargetButton)).expandX().left().height(EditorGlobals.buttonHeight).padRight(2.0f);
        this.bonesGroupBox.addLabelRow(EditorGlobals.localize("Bones"), bonesTable).pad(0.0f);
        Actor[] optionActors = new Actor[]{this.localCheckBox, this.relativeCheckBox};
        PropertyGroupHeader optionsHeader = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.bonesGroupBox.addRow(false, optionsHeader, optionActors);
        Actor[] actorArray = new Actor[]{(Actor)targetTable};
        String text = EditorGlobals.localize("Target");
        this.bonesGroupBox.addRow(true, new Label(text, EditorGlobals.skin), actorArray).padLeft(0.0f).padTop(1.0f);
        this.contentTable.add(this.bonesGroupBox).expandX().fillX().padLeft(-2.0f).row();
        new EditorTooltip(this.bonesContainer, EditorGlobals.localizeTooltip("View the bones that the constraint manipulates, drag to reorder"));
        new EditorTooltip(this.targetBoneLabel, EditorGlobals.localizeTooltip("Select the bone that is the constraint's target"));
        new EditorTooltip(this.skinRemoveButton, EditorGlobals.localizeTooltip("Remove the constraint from the skin"));
        new EditorTooltip(this.localCheckBox, EditorGlobals.localizeTooltip("When unchecked, the constrained bone's world transform is set to the target bone's world transform\n\nWhen checked, the constrained bone's local transform is set to the target bone's local transform"));
        new EditorTooltip(this.relativeCheckBox, EditorGlobals.localizeTooltip("When checked, the difference between the constrained bone and the target bone is added to the constrained bone"));
    }
}

