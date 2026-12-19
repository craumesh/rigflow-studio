package org.rigflow.editor.tool.mode;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.tree.ItemTreeNode;
import org.rigflow.editor.undo.UndoManager;

final class SetImagesParentMode extends BoneSelectMode {
    private SkeletonModel skeleton;
    private Array<ItemTreeNode> imageNodes;
    private Array<AttachmentModel> attachments;
    private Array<ItemTreeNode> movedItems;
    private Table toastTable;
    private ImageTextButton actionButton;

    SetImagesParentMode(SkeletonModel skeletonModel, Array<ItemTreeNode> nodeList, Array<AttachmentModel> attachmentList, Array<ItemTreeNode> movedList, Table table, ImageTextButton setParentButton) {
        this.skeleton = skeletonModel;
        this.imageNodes = nodeList;
        this.attachments = attachmentList;
        this.movedItems = movedList;
        this.toastTable = table;
        this.actionButton = setParentButton;
    }

    @Override
    public boolean isValidTarget(Object target) {
        if (EditorGlobals.getActiveSkeleton(target) != this.skeleton) {
            return false;
        }
        int count = this.imageNodes.size;
        for (int j = 0; j < count; ++j) {
            ItemTreeNode itemTreeNode = this.imageNodes.get(j);
            if (EditorGlobals.tree.treeHierarchyHelper.canDrop(null, null, itemTreeNode, this.attachments.get(j), target, this.movedItems)) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        UndoManager.beginGroup();
        int count = this.imageNodes.size;
        for (int j = 0; j < count; ++j) {
            ItemTreeNode itemTreeNode = this.imageNodes.get(j);
            AttachmentModel attachment = this.attachments.get(j);
            EditorGlobals.tree.treeHierarchyHelper.dropItem(itemTreeNode, attachment, target, count > 1);
            EditorGlobals.tree.treeHierarchyHelper.finishDrop();
        }
        ItemTreeNode targetNode = EditorGlobals.selectionHistory.findNode(target);
        if (targetNode != null) {
            EditorGlobals.tree.scrollToNode(targetNode);
        }
        this.shouldRestoreSelection = false;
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
        return (this.imageNodes.size == 1 ? EditorGlobals.localize("Image") : EditorGlobals.localize("Images")) + ": " + EditorGlobals.localize("Set Parent");
    }
}

