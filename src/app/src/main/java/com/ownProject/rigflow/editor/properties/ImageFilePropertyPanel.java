package com.ownProject.rigflow.editor.properties;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.properties.attachment.SetParentToggleListener;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;

public final class ImageFilePropertyPanel extends TreePropertyContainer {
    public ImageTextButton setParentButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Set Parent"), "setParent");
    public ImageFileItem imageFileItem;

    public ImageFilePropertyPanel() {
        this.contentTable.add(this.setParentButton);
        new EditorTooltip(this.setParentButton, EditorGlobals.localizeTooltip("Sets the image's parent slot"), "Set Parent");
        this.setParentButton.addListener(new SetParentToggleListener(this));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode treeNode = selectedNodes.first();
        this.imageFileItem = (ImageFileItem)treeNode.getValue();
        this.label.setText(EditorGlobals.localize("Image File") + ": " + this.imageFileItem.parentPath + this.imageFileItem.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
    }
}

