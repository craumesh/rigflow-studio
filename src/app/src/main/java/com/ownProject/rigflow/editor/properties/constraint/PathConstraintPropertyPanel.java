package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.ui.color.ColorPickerButton;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.viewport.BoneLabelWidget;
import com.ownProject.rigflow.editor.viewport.SlotLabelWidget;
import com.ownProject.rigflow.editor.viewport.SlotPathLabelWidget;

public abstract class PathConstraintPropertyPanel extends PropertyPanelBase {
    PropertyGroupBox mainGroupBox = new PropertyGroupBox();
    ColorPickerButton colorPickerButton;
    SlotLabelWidget slotLabelWidget;
    BoneLabelWidget boneLabelWidget;
    SlotPathLabelWidget slotPathLabelWidget;
    Container<Actor> container = new Container().fill().minWidth(0.0f);
    public ImageButton editBonesButton;
    public ImageButton editTargetButton;
    ImageButton skinRemoveButton;

    public PathConstraintPropertyPanel() {
        this.colorPickerButton = new ColorPickerButton(true);
        this.boneLabelWidget = new BoneLabelWidget(false);
        this.slotLabelWidget = new SlotLabelWidget();
        this.slotPathLabelWidget = new SlotPathLabelWidget();
        this.editBonesButton = EditorGlobals.createToggleImageButton("edit", "hoverToggle");
        this.editTargetButton = EditorGlobals.createToggleImageButton("edit", "hoverToggle");
        this.skinRemoveButton = EditorGlobals.createImageButton("skinRemove", UiStyleNames.BTN_GHOST_ACTION);
        this.skinRemoveButton.pad(0.0f);
        Table bonesTable = new Table();
        bonesTable.add(this.container).fill().height(EditorGlobals.buttonHeight + 2.0f);
        bonesTable.add(new OverlayStack(this.editBonesButton)).expandX().left().height(EditorGlobals.buttonHeight).padRight(2.0f);
        Table targetTable = new Table();
        targetTable.add(this.slotLabelWidget).height(EditorGlobals.buttonHeight + 2.0f);
        targetTable.add(this.slotPathLabelWidget).left().height(EditorGlobals.buttonHeight + 2.0f);
        targetTable.add(new OverlayStack(this.editTargetButton)).expandX().left().height(EditorGlobals.buttonHeight).padRight(2.0f);
        this.mainGroupBox.addLabelRow(EditorGlobals.localize("Bones"), bonesTable).pad(0.0f);
        this.mainGroupBox.addLabelRow(EditorGlobals.localize("Target"), targetTable).pad(0.0f);
        this.contentTable.add(this.mainGroupBox).expandX().fillX().padLeft(-2.0f).row();
        new EditorTooltip(this.colorPickerButton, EditorGlobals.localizeTooltip("View the bones that the constraint manipulates"));
        new EditorTooltip(this.slotLabelWidget, EditorGlobals.localizeTooltip("Select the slot that is the constraint's target"));
        new EditorTooltip(this.slotPathLabelWidget, EditorGlobals.localizeTooltip("Select the attachment that is the constraint's target"));
        new EditorTooltip(this.skinRemoveButton, EditorGlobals.localizeTooltip("Remove the constraint from the skin"));
    }
}

