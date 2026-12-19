package com.ownProject.rigflow.editor.properties.bone;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.toolbar.ToolbarRowGroup;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.tooltip.HoverTooltipListener;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.BoneRenderer;

public abstract class BonePropertyPanel extends PropertyPanelBase {
    public ImageTextButton setParentButton;
    public ImageTextButton addToSkinButton;
    public ImageTextButton splitButton;
    public IconSelectBox iconSelectBox;
    NumericTextField lengthField;
    ColorPreviewButton boneColorButton;
    PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
    CheckBox rotationCheckBox;
    CheckBox scaleCheckBox;
    CheckBox reflectionCheckBox;
    CheckBox nameCheckBox;
    HotkeyTooltip rotationTooltip;
    HotkeyTooltip scaleTooltip;
    HotkeyTooltip reflectionTooltip;
    private Table iconsTable;
    ImageButton boneIconButton;
    private ButtonGroup<ImageButton> buttonGroup;
    EditorCheckBox selectCheckBox;
    ImageButton skinRemoveButton;

    public BonePropertyPanel() {
        this.lengthField = new NumericTextField(0.6f, "", "blank");
        this.lengthField.decimals = 2;
        this.lengthField.setAlignment(Align.left);
        this.lengthField.setFocusTraversal(false);
        this.lengthField.scrollIncrement = 10.0f;
        this.selectCheckBox = new EditorCheckBox(EditorGlobals.localize("Select"));
        this.setParentButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Set Parent"), "setParent");
        this.addToSkinButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Add to Skin"), "skinAdd");
        this.splitButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Split"), "split");
        this.boneColorButton = new ColorPreviewButton(EditorGlobals.localize("Set bone color"), "default");
        this.rotationCheckBox = new EditorCheckBox(EditorGlobals.localize("Rotation"));
        this.scaleCheckBox = new EditorCheckBox(EditorGlobals.localize("Scale"));
        this.nameCheckBox = new EditorCheckBox(EditorGlobals.localize("Name"));
        this.reflectionCheckBox = new EditorCheckBox(EditorGlobals.localize("Reflection"));
        Cell<Label> cell = (Cell)this.rotationCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        Cell<Label> scaleLabelCell = (Cell)this.scaleCheckBox.getLabelCell().fillX().minWidth(0.0f);
        scaleLabelCell.getActor().setEllipsis(true);
        Cell<Label> reflectionLabelCell = (Cell)this.reflectionCheckBox.getLabelCell().fillX().minWidth(0.0f);
        reflectionLabelCell.getActor().setEllipsis(true);
        this.skinRemoveButton = EditorGlobals.createImageButton("skinRemove", UiStyleNames.BTN_GHOST_ACTION);
        this.skinRemoveButton.pad(0.0f);
        this.rotationTooltip = new HotkeyTooltip(EditorGlobals.localize("Unavailable for bones constrained by a two bone IK constraint"));
        this.rotationTooltip.delayScale = 0.5f;
        this.scaleTooltip = new HotkeyTooltip(EditorGlobals.localize("Unavailable for bones constrained by a two bone IK constraint"));
        this.scaleTooltip.delayScale = 0.5f;
        this.reflectionTooltip = new HotkeyTooltip(EditorGlobals.localize("Unavailable for bones constrained by a two bone IK constraint"));
        this.reflectionTooltip.delayScale = 0.5f;
        this.iconSelectBox = new IconSelectBox(new Array<>(), new Array<>(), "icons");
        this.boneIconButton = new ImageButton(EditorGlobals.skin, "boneIcon");
        this.boneIconButton.padTop(1.0f);
        ImageButtonStyle imageButtonStyle = new ImageButtonStyle(this.boneIconButton.getStyle());
        imageButtonStyle.up = EditorGlobals.skin.getDrawable("button-blank");
        this.boneIconButton.setStyle(imageButtonStyle);
        HoverTooltipListener tooltipListener = new HoverTooltipListener(this.boneIconButton, true);
        this.boneIconButton.addListener(tooltipListener);
        this.iconsTable = EditorGlobals.rowTable(0);
        this.buttonGroup = new EditorButtonGroup<>();
        for (String iconName : BoneRenderer.ICON_NAMES) {
            if (this.iconsTable.getChildren().size % 6 == 0) {
                this.iconsTable.row();
            }
            ImageButton iconButton = new ImageButton(EditorGlobals.skin, "boneIconPopup");
            iconButton.padTop(1.0f);
            iconButton.getImage().setScaling(Scaling.none);
            ImageButtonStyle iconButtonStyle = new ImageButtonStyle(iconButton.getStyle());
            iconButtonStyle.imageUp = EditorGlobals.skin.getDrawable(iconName.equals("bone") || iconName.equals("null") ? "icon-" + iconName : "bone-" + iconName);
            iconButton.setStyle(iconButtonStyle);
            iconButton.setProgrammaticChangeEvents(false);
            this.iconsTable.add(iconButton).size(EditorGlobals.iconButtonWidth - 2.0f, EditorGlobals.buttonHeight);
            this.buttonGroup.add(iconButton);
        }
        this.iconsTable.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                ImageButton imageButton = inputEvent.getTarget().firstAscendant(ImageButton.class);
                imageButton.setChecked(false);
                boneIconButton.getStyle().imageUp = imageButton.getStyle().imageUp;
                BaseDrawable imageUp = (BaseDrawable)imageButton.getStyle().imageUp;
                String iconName = imageUp.getName().replace("bone-", "").replace("icon-", "");
                UndoManager.beginGroup();
                Array<ItemTreeNode> selectedNodes = EditorGlobals.selectionHistory.getSelection().toArray();
                for (ItemTreeNode itemTreeNode : selectedNodes) {
                    BoneModel bone = (BoneModel)itemTreeNode.getValue();
                    UndoManager.record(bone);
                    bone.length = iconName.equals("bone") ? 100.0f : 0.0f;
                    lengthField.setValue(bone.length);
                    bone.iconName = iconName.equals("null") ? "bone" : iconName;
                }
            }
        });
        tooltipListener.table.add(this.iconsTable).growX();
        this.propertyGroupBox.addInnerRow(new PropertyGroupHeader("icon-inherit", EditorGlobals.localize("Inherit")), this.rotationCheckBox, this.scaleCheckBox, this.reflectionCheckBox);
        this.propertyGroupBox.addInnerRow(new PropertyGroupHeader("icon-boneLength", EditorGlobals.localize("Length")), this.lengthField);
        this.propertyGroupBox.addInnerRow(new PropertyGroupHeader("icon-boneIcon", EditorGlobals.localize("Icon")), this.boneIconButton, this.nameCheckBox, this.selectCheckBox);
        Table iconRow = (Table)this.propertyGroupBox.getChildren().peek();
        iconRow.getCell(this.boneIconButton).width(EditorGlobals.iconButtonWidth).padLeft(5.0f);
        this.propertyGroupBox.addLastRow(new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color")), this.boneColorButton);
        ToolbarRowGroup buttonRow = new ToolbarRowGroup();
        buttonRow.align = Align.center;
        buttonRow.space = 4.0f;
        buttonRow.wrap = true;
        buttonRow.wrapSpace = 4.0f;
        buttonRow.addActor(this.setParentButton);
        buttonRow.addActor(new OverlayStack(this.addToSkinButton));
        buttonRow.addActor(this.splitButton);
        this.contentTable.add(this.propertyGroupBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(this.iconSelectBox).padRight(-3.0f).row();
        this.contentTable.add(buttonRow).padTop(-1.0f).fillX();
        new EditorTooltip(this.selectCheckBox, EditorGlobals.localizeTooltip("When unchecked, the bone won't be selectable in the viewport"));
        new EditorTooltip(this.setParentButton, EditorGlobals.localizeTooltip("Sets the parent bone"), "Set Parent");
        new EditorTooltip(this.addToSkinButton, EditorGlobals.localizeTooltip("Adds the bone to the current skin"));
        new EditorTooltip(this.splitButton, EditorGlobals.localizeTooltip("Divides a bone into multiple bones of equal length"));
        new EditorTooltip(this.rotationCheckBox, EditorGlobals.localizeTooltip("When unchecked, the bone won't inherit rotate from parent bones"));
        new EditorTooltip(this.scaleCheckBox, EditorGlobals.localizeTooltip("When unchecked, the bone won't inherit scale from parent bones"));
        new EditorTooltip(this.reflectionCheckBox, EditorGlobals.localizeTooltip("When unchecked, negative parent scale will not cause the bone to flip"));
        new EditorTooltip(this.skinRemoveButton, EditorGlobals.localizeTooltip("Remove the bone from the skin"));
        new EditorTooltip(this.nameCheckBox, EditorGlobals.localizeTooltip("When checked, the bone's name is always shown in the viewport"));
    }

    final void reset(boolean hideConstraints, boolean constraintsOnly) {
        Array<String> icons = Array.with("icon-new", "icon-bone", "icon-slot-colored", "icon-skinPlaceholder", "icon-skeletonAttachment", "icon-boundingBox-colored", "icon-clipping-colored", "icon-path-colored", "icon-point-colored", "icon-new-disabled");
        Array<String> labels = Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Bone"), EditorGlobals.localize("Slot"), EditorGlobals.localize("Skin Placeholder"), EditorGlobals.localize("Skeleton Attachment"), EditorGlobals.localize("Bounding Box"), EditorGlobals.localize("Clipping"), EditorGlobals.localize("Path"), EditorGlobals.localize("Point"));
        icons.removeValue("icon-skeletonAttachment", false);
        labels.removeValue(EditorGlobals.localize("Skeleton Attachment"), false);
        IntArray previousItems = this.iconSelectBox.separatorIndices;
        this.iconSelectBox.separatorIndices.size = 0;
        this.iconSelectBox.separatorIndices.add(2);
        if (constraintsOnly) {
            icons.clear();
            icons.addAll(new String[]{"icon-new", "icon-constraintIK-colored", "icon-constraintPath-colored", "icon-constraintTransform-colored", "icon-new-disabled"});
            labels.clear();
            labels.addAll(new String[]{EditorGlobals.localize("New..."), EditorGlobals.localize("IK Constraint"), EditorGlobals.localize("Path Constraint"), EditorGlobals.localize("Transform Constraint")});
        } else if (!hideConstraints) {
            icons.removeValue("icon-new-disabled", false);
            icons.addAll(new String[]{"icon-constraintIK-colored", "icon-constraintPath-colored", "icon-constraintTransform-colored", "icon-new-disabled"});
            labels.addAll(new String[]{EditorGlobals.localize("IK Constraint"), EditorGlobals.localize("Path Constraint"), EditorGlobals.localize("Transform Constraint")});
            this.iconSelectBox.separatorIndices.add(7);
        }
        this.iconSelectBox.setItemsWithIconNames(labels, icons);
    }

    @Override
    public void onDelete() {
        ProjectActions actions = EditorGlobals.projectActions;
        if (!actions.uiSelection.isEmpty()) {
            int childCount = 0;
            Array<ItemTreeNode> selectedNodes = actions.selectionHistory.getSelection().toArray();
            for (ItemTreeNode itemTreeNode : selectedNodes) {
                BoneModel selectedBone = (BoneModel)itemTreeNode.getValue();
                for (BoneModel bone : selectedBone.skeleton.bones) {
                    if (bone.parent != selectedBone) continue;
                    ++childCount;
                }
            }
            String message;
            if (childCount == 0) {
                message = actions.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this bone?") : EditorGlobals.localize("Are you sure you want to delete these bones?");
            } else {
                message = actions.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this bone and all child bones?") : EditorGlobals.localize("Are you sure you want to delete these bones and all child bones?");
            }
            new DeleteBonesConfirmDialog(actions, EditorGlobals.localize("Confirm Delete")).text(message).show(EditorGlobals.stage);
        }
    }

    final void applyTransformMode(BoneModel bone) {
        if (this.rotationCheckBox.isChecked() && this.scaleCheckBox.isChecked()) {
            bone.transformMode = TransformMode.normal;
        } else if (!this.rotationCheckBox.isChecked() && !this.scaleCheckBox.isChecked()) {
            bone.transformMode = TransformMode.onlyTranslation;
        } else if (this.scaleCheckBox.isChecked()) {
            bone.transformMode = TransformMode.noRotationOrReflection;
        } else if (this.rotationCheckBox.isChecked()) {
            bone.transformMode = this.reflectionCheckBox.isChecked() ? TransformMode.noScale : TransformMode.noScaleOrReflection;
        }
    }

    public void selectIcon(String iconName, float length) {
        if (iconName.equals("bone") && length < 1.0f) {
            iconName = "null";
        }
        this.buttonGroup.uncheckAll();
        SnapshotArray<Actor> children = this.iconsTable.getChildren();
        int childCount = children.size;
        for (int i = 0; i < childCount; ++i) {
            ImageButton imageButton = (ImageButton)children.get(i);
            BaseDrawable imageUp = (BaseDrawable)imageButton.getStyle().imageUp;
            if (imageUp.getName().replace("bone-", "").replace("icon-", "").equals(iconName)) {
                imageButton.setChecked(true);
                if (iconName.equals("bone")) {
                    ImageButtonStyle boneIconStyle = this.boneIconButton.getStyle();
                    Drawable iconDrawable;
                    if (length == 0.0f) {
                        iconDrawable = imageButton.getStyle().imageUp;
                    } else {
                        iconDrawable = EditorGlobals.skin.getDrawable("icon-bone");
                    }
                    boneIconStyle.imageUp = iconDrawable;
                    break;
                }
                this.boneIconButton.getStyle().imageUp = imageButton.getStyle().imageUp;
                break;
            }
        }
    }

    public static float parseBoneLength(String rawText, Float baseValue) {
        if (rawText == null) {
            return Float.NaN;
        }
        String text = rawText.trim();
        if (text.isEmpty()) {
            return Float.NaN;
        }
        try {
            float parsed;
            char firstChar = text.charAt(0);
            if (baseValue != null && Float.isFinite(baseValue) && (firstChar == '+' || firstChar == '*' || firstChar == '/')) {
                float operand = Float.parseFloat(text.substring(1).trim().replace(',', '.'));
                if (!Float.isFinite(operand)) {
                    return Float.NaN;
                }
                if (firstChar == '+') {
                    parsed = baseValue + operand;
                } else if (firstChar == '*') {
                    parsed = baseValue * operand;
                } else {
                    if (operand == 0.0f) {
                        return Float.NaN;
                    }
                    parsed = baseValue / operand;
                }
            } else {
                parsed = Float.parseFloat(text.replace(',', '.'));
            }
            if (!Float.isFinite(parsed)) {
                return Float.NaN;
            }
            return Math.max(0.0f, parsed);
        }
        catch (NumberFormatException ignored) {
            return Float.NaN;
        }
    }

    public static void updateBoneRotationAfterInheritToggle(BoneModel bone) {
        if (!bone.inheritsRotation()) {
            bone.setupRotation = bone.getWorldRotationX();
        } else if (bone.parent != null) {
            bone.setupRotation -= bone.parent.getWorldRotationX();
            if (bone.getReflectionSign() < 0.0f) {
                bone.setupRotation = 360.0f - bone.setupRotation;
            }
        }
    }
}

