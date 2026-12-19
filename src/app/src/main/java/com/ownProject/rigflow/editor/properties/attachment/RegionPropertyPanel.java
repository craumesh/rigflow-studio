package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.RegionImagePathInputListener;
import com.ownProject.rigflow.editor.mesh.RegionToMeshToggleListener;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;

public final class RegionPropertyPanel extends AttachmentPropertyPanel {
    public CheckBox meshCheckBox;
    public EditorTextField imagePathField = new EditorTextField("", "blank");

    public RegionPropertyPanel() {
        this.meshCheckBox = new EditorCheckBox(EditorGlobals.localize("Mesh"));
        Cell<Label> cell = (Cell)this.meshCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        new EditorTooltip(this.imagePathField, EditorGlobals.localizeTooltip("The image path relative to the image folder"));
        Actor[] actors = new Actor[]{this.imagePathField};
        Actor actor = new PropertyGroupHeader("icon-imagePath", EditorGlobals.localize("Image path"));
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{this.selectCheckBox, this.exportCheckBox, this.nameCheckBox};
        actor = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{new OverlayStack(this.meshCheckBox)};
        actor = null;
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{this.colorPreviewButton};
        actor = new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color"));
        this.attachmentPropertyBox.addRow(true, actor, actors);
        this.contentTable.add(this.attachmentPropertyBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(this.slotButtonsTable);
        this.imagePathField.addListener(new RegionImagePathInputListener(this));
        this.meshCheckBox.addListener(new RegionToMeshToggleListener(this));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode treeNode = selection.first();
        this.loadRegion((RegionAttachmentModel)treeNode.getValue());
    }

    public void loadRegion(RegionAttachmentModel regionAttachmentModel) {
        this.attachmentModel = regionAttachmentModel;
        this.label.setText(EditorGlobals.localize("Region") + ": " + regionAttachmentModel.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.exportCheckBox.setChecked(regionAttachmentModel.exportEnabled);
        this.selectCheckBox.setChecked(regionAttachmentModel.selectable);
        this.nameCheckBox.setChecked(regionAttachmentModel.deformEnabled);
        this.meshCheckBox.setChecked(false);
        this.meshCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.imagePathField.setText(regionAttachmentModel.getImagePath());
        String hintText = "<" + regionAttachmentModel.name + ">";
        this.imagePathField.setMessageText(hintText);
        boolean animateMode = EditorGlobals.editor.animateMode;
        this.imagePathField.setDisabled(animateMode);
        this.colorPreviewButton.setColor(regionAttachmentModel.color);
        animateMode = EditorGlobals.editor.animateMode;
        this.colorPreviewButton.setDisabled(animateMode);
        animateMode = EditorGlobals.editor.animateMode;
        this.duplicateButton.setDisabled(animateMode);
    }
}

