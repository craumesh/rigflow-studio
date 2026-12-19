package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class SetAttachmentsParentMode extends BoneSelectMode {
    private boolean requireSameSkeleton;
    private Array<EditorModelBase> attachments;
    private Array<ItemTreeNode> attachmentNodes;
    private Array<ItemTreeNode> movedItems;
    private Table toastTable;
    private ImageTextButton actionButton;

    SetAttachmentsParentMode(boolean sameSkeletonOnly, Array<EditorModelBase> attachmentList, Array<ItemTreeNode> nodeList, Array<ItemTreeNode> movedList, Table table, ImageTextButton setParentButton) {
        this.requireSameSkeleton = sameSkeletonOnly;
        this.attachments = attachmentList;
        this.attachmentNodes = nodeList;
        this.movedItems = movedList;
        this.toastTable = table;
        this.actionButton = setParentButton;
    }

    @Override
    public boolean isValidTarget(Object target) {
        if (this.requireSameSkeleton && EditorGlobals.getActiveSkeleton(target) != ((AttachmentModel)this.attachments.first()).getActiveSkeleton()) {
            return false;
        }
        int count = this.attachments.size;
        for (int j = 0; j < count; ++j) {
            if (EditorGlobals.tree.treeHierarchyHelper.canDrop(null, null, this.attachmentNodes.get(j), this.attachments.get(j), target, this.movedItems)) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        UndoManager.beginGroup();
        int count = this.attachments.size;
        for (int j = 0; j < count; ++j) {
            EditorGlobals.tree.treeHierarchyHelper.dropItem(this.attachmentNodes.get(j), this.attachments.get(j), target, count > 1);
        }
        EditorGlobals.tree.treeHierarchyHelper.finishDrop();
        return true;
    }

    @Override
    public void onFinish() {
        if (this.toastTable != null) {
            EditorGlobals.finishActions(this.toastTable);
        }
        this.actionButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return (this.attachments.size == 1 ? EditorGlobals.localize("Attachment") : EditorGlobals.localize("Attachments")) + ": " + EditorGlobals.localize("Set Parent");
    }
}

