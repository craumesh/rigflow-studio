package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.PolygonEditToolbar;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.path.PolygonEditMode;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.SlotLabelWidget;

public final class ClippingEditPanel extends AttachmentPropertyPanel {
    public ImageTextButton editClippingButton = new ImageTextButton(EditorGlobals.localize("Edit Clipping"), EditorGlobals.skin, "editClipping");
    private ImageTextButton freezeButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Freeze"), "freeze");
    public SlotLabelWidget endSlotLabel = new SlotLabelWidget();
    public ImageButton endSlotEditButton = EditorGlobals.createImageButton("edit", "hoverToggle");

    public ClippingEditPanel() {
        Table table = new Table();
        table.add(this.endSlotLabel).fill().height(EditorGlobals.buttonHeight + 2.0f);
        table.add(new OverlayStack(this.endSlotEditButton)).height(EditorGlobals.buttonHeight).expandX().left().padRight(2.0f);
        this.attachmentPropertyBox.addLabelRow(EditorGlobals.localize("End slot"), table).pad(0.0f);
        this.attachmentPropertyBox.addRow(false, new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options")), this.selectCheckBox, this.exportCheckBox, this.nameCheckBox);
        this.attachmentPropertyBox.addRow(true, new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color")), this.colorPreviewButton);
        this.contentTable.add(this.attachmentPropertyBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(EditorGlobals.rowTable(4, new OverlayStack(this.editClippingButton), new OverlayStack(this.freezeButton))).row();
        this.contentTable.add(this.slotButtonsTable).row();
        new EditorTooltip(this.editClippingButton, EditorGlobals.localizeTooltip("Modify the clipping polygon vertices"));
        new EditorTooltip(this.freezeButton, EditorGlobals.localizeTooltip("Sets the clipping polygon's current rotation as 0 and scale as 1"));
        new EditorTooltip(this.endSlotLabel, EditorGlobals.localizeTooltip("Select the slot after which clipping ends"));
        new EditorTooltip(this.endSlotEditButton, EditorGlobals.localizeTooltip("Set the slot after which clipping ends"));
        this.freezeButton.addListener(new ClippingFreezeTransformListener(this));
        this.editClippingButton.addListener(new ClippingEditToggleListener(this));
        this.endSlotEditButton.addListener(new ClippingEndSlotEditListener(this));
        this.endSlotLabel.addListener(new ClippingEndSlotClickListener(this, -1));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode treeNode = selection.first();
        this.setClipping((ClippingAttachmentModel)treeNode.getValue());
    }

    public void setClipping(ClippingAttachmentModel clipping) {
        this.attachmentModel = clipping;
        this.label.setText(EditorGlobals.localize("Clipping") + ": " + clipping.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.endSlotLabel.setSlot(clipping.endSlot);
        this.colorPreviewButton.setColor(clipping.color);
        this.selectCheckBox.setChecked(clipping.selectable);
        this.exportCheckBox.setChecked(clipping.exportEnabled);
        this.nameCheckBox.setChecked(clipping.deformEnabled);
    }

    static final class ClippingEditToggleListener extends ChangeListener {
        private ClippingEditPanel panel;

        ClippingEditToggleListener(ClippingEditPanel clippingEditPanel) {
            this.panel = clippingEditPanel;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            if (this.panel.editClippingButton.isChecked()) {
                PolygonEditToolbar polygonEditToolbar = new PolygonEditToolbar((ClippingAttachmentModel)this.panel.attachmentModel, EditorGlobals.tree.propertyPanels.clippingEditPanel.editClippingButton);
                EditorGlobals.editor.setMode(new PolygonEditMode(polygonEditToolbar, (ClippingAttachmentModel)this.panel.attachmentModel));
            } else {
                EditorGlobals.editor.cancelMode();
            }
        }
    }

    static final class ClippingEndSlotClickListener extends ClickListener {
        private ClippingEditPanel panel;

        ClippingEndSlotClickListener(ClippingEditPanel clippingEditPanel, int mouseButton) {
            super(mouseButton);
            this.panel = clippingEditPanel;
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            ClippingAttachmentModel clipping = (ClippingAttachmentModel)this.panel.attachmentModel;
            TreePanel treePanel = EditorGlobals.tree;
            EditorModelBase target = clipping.endSlot;
            if (!treePanel.selectItem(target, true)) {
                target = clipping.endSlot.drawOrderPart;
                treePanel = EditorGlobals.tree;
                treePanel.selectItem(target, true);
            }
            EditorGlobals.tree.refreshTree();
        }
    }

    static final class ClippingFreezeTransformListener extends ChangeListener {
        private ClippingEditPanel panel;

        ClippingFreezeTransformListener(ClippingEditPanel clippingEditPanel) {
            this.panel = clippingEditPanel;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            EditorGlobals.editor.cancelMode();
            if (!this.panel.isCurrentPropertyPanel()) {
                return;
            }
            ClippingAttachmentModel clipping = (ClippingAttachmentModel)this.panel.attachmentModel;
            UndoManager.beginAndRecord(clipping);
            clipping.rotation = 0.0f;
            clipping.scaleX = 1.0f;
            clipping.setupScaleY = 1.0f;
            EditorGlobals.ui.updateToolbar();
        }
    }
}
