package com.ownProject.rigflow.editor.properties.slot;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tree.SelectDrawOrderRootListener;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;

public abstract class SlotPropertyPanel extends PropertyPanelBase {
    private ImageButton drawOrderRootButton;
    public ImageTextButton setParentButton;
    public ColorPreviewButton slotColorButton;
    public ColorPreviewButton slotDarkColorButton;
    EditorCheckBox tintBlackCheckBox;
    public SlotModel slotModel;
    SelectBox<String> hoverSelectBox;
    public ImageButton keyNoneButton;
    PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
    public IconSelectBox boneSelectBox;
    Array<String> items;
    private Cell<ColorPreviewButton> darkColorCell;

    public SlotPropertyPanel() {
        this.drawOrderRootButton = EditorGlobals.createImageButton("drawOrderRoot", UiStyleNames.BTN_GHOST_ACTION);
        this.drawOrderRootButton.pad(0.0f);
        this.drawOrderRootButton.addListener(new SelectDrawOrderRootListener(this));
        new EditorTooltip(this.drawOrderRootButton, EditorGlobals.localizeTooltip("Select in the draw order"));
        this.setParentButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Set Parent"), "setParent");
        this.slotColorButton = new ColorPreviewButton(EditorGlobals.localize("Set slot color"), "default") {
            @Override
            public void onColorChanged() {
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        };
        this.slotDarkColorButton = new ColorPreviewButton(EditorGlobals.localize("Set slot dark color"), "default") {
            @Override
            public void onColorChanged() {
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        };
        this.slotDarkColorButton.setAlphaEnabled(false);
        this.keyNoneButton = new ImageButton(EditorGlobals.skin, "keyNone");
        this.tintBlackCheckBox = new EditorCheckBox(EditorGlobals.localize("Tint black"));
        Cell<Label> checkBoxCell = (Cell)this.tintBlackCheckBox.getLabelCell().fillX().minWidth(0.0f);
        checkBoxCell.getActor().setEllipsis(true);
        this.hoverSelectBox = new EditorSelectBox(true, "hover");
        this.hoverSelectBox.setItems(EditorGlobals.localize("Normal"), EditorGlobals.localize("Additive"), EditorGlobals.localize("Multiply"), EditorGlobals.localize("Screen"));
        this.items = Array.with("icon-new", "icon-bone", "icon-skinPlaceholder", "icon-boundingBox-colored", "icon-clipping-colored", "icon-path-colored", "icon-point-colored", "icon-new-disabled");
        this.boneSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Bone"), EditorGlobals.localize("Skin Placeholder"), EditorGlobals.localize("Bounding Box"), EditorGlobals.localize("Clipping"), EditorGlobals.localize("Path"), EditorGlobals.localize("Point")), this.items, "icons");
        this.boneSelectBox.separatorIndices.add(1);
        new EditorTooltip(this.keyNoneButton, EditorGlobals.localizeTooltip("Set a slot color key"), "Color");
        Table table = new Table(EditorGlobals.skin).left();
        table.defaults().height(EditorGlobals.buttonHeight - 2.0f).padTop(-1.0f);
        table.add(this.slotColorButton).padRight(4.0f);
        this.darkColorCell = table.add(this.slotDarkColorButton);
        table.add(this.keyNoneButton);
        Actor[] actors = new Actor[]{this.hoverSelectBox};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-blending", EditorGlobals.localize("Blending"));
        this.propertyGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{table, this.tintBlackCheckBox};
        propertyGroupHeader = new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color"));
        this.propertyGroupBox.addRow(true, propertyGroupHeader, actors);
        ((Table)table.getParent()).getCell(table).minWidth(Value.prefWidth);
        table = new Table(EditorGlobals.skin);
        table.add(this.boneSelectBox).padRight(-3.0f);
        table.add(this.setParentButton);
        this.contentTable.add(this.propertyGroupBox).expandX().fillX().padLeft(-2.0f);
        this.contentTable.row();
        this.contentTable.add(table);
    }

    final void setDarkColorVisible(boolean visible) {
        if (visible) {
            this.darkColorCell.setActor(this.slotDarkColorButton).padRight(4.0f);
        } else {
            Cell<ColorPreviewButton> cell = this.darkColorCell;
            cell.setActor((Actor)null);
            cell.padRight(0.0f);
        }
    }

    @Override
    public final void setFocusButtonVisible(boolean showFocus, boolean boneHierarchy) {
        if (showFocus || EditorGlobals.prefs.treeFilter && EditorGlobals.prefs.treeFilters.notEmpty() && !EditorGlobals.prefs.treeFilters.contains("bones", false)) {
            this.drawOrderRootButton.remove();
        } else {
            this.headerButtonsTable.addActorAt(0, this.drawOrderRootButton);
        }
        super.setFocusButtonVisible(showFocus, boneHierarchy);
    }
}

