package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.SkinPlaceholderNewAttachmentListener;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;

public final class SkinPlaceholderNewAttachmentPanel extends AttachmentPropertyPanel {
    public SkinPlaceholderNewAttachmentPanel() {
        Array<String> icons = Array.with("icon-new", "icon-boundingBox-colored", "icon-clipping-colored", "icon-path-colored", "icon-point-colored", "icon-new-disabled");
        this.skinPlaceholderSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Bounding Box"), EditorGlobals.localize("Clipping"), EditorGlobals.localize("Path"), EditorGlobals.localize("Point")), icons, "icons");
        this.contentTable.add(this.skinPlaceholderSelectBox).padRight(-7.0f);
        this.contentTable.add(this.setParentButton);
        this.skinPlaceholderSelectBox.addListener(new SkinPlaceholderNewAttachmentListener(this));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode treeNode = selectedNodes.first();
        this.setSkinPlaceholder((SkinPlaceholderModel)treeNode.getValue());
    }

    public void setSkinPlaceholder(SkinPlaceholderModel placeholder) {
        this.attachmentModel = placeholder;
        this.label.setText(EditorGlobals.localize("Skin Placeholder") + ": " + placeholder.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.skinPlaceholderSelectBox.setDisabled(EditorGlobals.editor.animateMode || placeholder.getActiveSkeleton().skin == null);
    }
}

