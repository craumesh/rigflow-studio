package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.tree.ImageFilesSetParentToggleListener;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;

public final class MultiImageFilePropertyPanel extends TreePropertyContainer {
    public ImageTextButton setParentButton;
    public final Array<ItemTreeNode> items = new Array<>();

    public MultiImageFilePropertyPanel() {
        this.setParentButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Set Parent"), "setParent");
        this.contentTable.add(this.setParentButton);
        new EditorTooltip(this.setParentButton, EditorGlobals.localizeTooltip("Sets the image's parent slot"), "Set Parent");
        this.setParentButton.addListener(new ImageFilesSetParentToggleListener(this));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        this.label.setText(selectedNodes.size + " " + EditorGlobals.localize("Image Files"));
        this.items.clear();
        this.items.addAll(selectedNodes);
        boolean isAnimateMode = EditorGlobals.editor.animateMode;
        this.setParentButton.setDisabled(isAnimateMode);
    }
}

