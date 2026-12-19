package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Timer;
import com.badlogic.gdx.utils.Timer.Task;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.Comparator;

final class TreeDragSource extends Source {
    private final Task repaintTask;
    private TreePanel treePanel;
    private TreeHierarchyEditHelper treeHierarchyHelper;

    TreeDragSource(TreeHierarchyEditHelper treeHierarchyHelper, Actor actor, TreePanel treePanel) {
        super(actor);
        this.treeHierarchyHelper = treeHierarchyHelper;
        this.treePanel = treePanel;
        this.repaintTask = new Task() {
            @Override
            public void run() {
                Gdx.graphics.requestRendering();
            }
        };
    }

    @Override
    public Payload dragStart(InputEvent inputEvent, float x, float y, int pointer) {
        this.treeHierarchyHelper.selectionHistory.getClickListener().cancel();
        EditorGlobals.editor.cancelMode();
        UndoManager.beginGroup();
        ItemTreeNode node = (ItemTreeNode)this.treeHierarchyHelper.selectionHistory.getNodeAt(y);
        if (node == null) {
            if (this.treeHierarchyHelper.selectionHistory.getSelection().isEmpty()) {
                return null;
            }
        }
        if (node != null) {
            if (!this.treeHierarchyHelper.selectionHistory.getSelection().contains(node)) {
                this.treeHierarchyHelper.selectionHistory.getSelection().set(node);
                this.treePanel.syncSelectionState();
            }
        }
        Array<ItemTreeNode> draggedNodes = new Array<>();
        Class<?> dragType = null;
        Array<ItemTreeNode> selectedNodes = this.treeHierarchyHelper.selectionHistory.getSelection().toArray();
        for (ItemTreeNode selectedNode : selectedNodes) {
            Object item = selectedNode.getValue();
            boolean isDraggable = item instanceof BoneModel ? ((BoneModel)item).parent != null : (item instanceof SlotModel || item instanceof DrawOrderEntryModel || item instanceof ConstraintModel || item instanceof AttachmentModel || item instanceof ImageFileItem || item instanceof AudioFileItem || item instanceof SkeletonModel || item instanceof TreeFolderModel || item instanceof HierarchyModel);
            if (!isDraggable) continue;
            Class<?> itemType = item instanceof AttachmentModel ? AttachmentModel.class : item.getClass();
            if (dragType == null) {
                dragType = itemType;
            }
            if (dragType != itemType) {
                return null;
            }
            draggedNodes.add(selectedNode);
        }
        if (draggedNodes.isEmpty()) {
            return null;
        }
        if (dragType != SkeletonModel.class && this.treePanel.getSelectedSkeletons().size != 1) {
            return null;
        }
        boolean isSingleItemOnly = false;
        if (draggedNodes.notEmpty()) {
            isSingleItemOnly = !(dragType == ImageFileItem.class || dragType == AudioFileItem.class || dragType == AttachmentModel.class || dragType == SlotModel.class || dragType == BoneModel.class || dragType == DrawOrderEntryModel.class || dragType == ConstraintModel.class || dragType == SkeletonModel.class || dragType == TreeFolderModel.class || HierarchyModel.class.isAssignableFrom(dragType));
        }
        if (isSingleItemOnly) {
            draggedNodes.truncate(1);
        } else {
            draggedNodes.sort(new Comparator<ItemTreeNode>() {
                @Override
                public int compare(ItemTreeNode first, ItemTreeNode second) {
                    float deltaY = ((ItemTreeNodeLabel)first.getActor()).getY() - ((ItemTreeNodeLabel)second.getActor()).getY();
                    return deltaY == 0.0f ? 0 : (deltaY < 0.0f ? 1 : -1);
                }
            });
        }
        if (dragType != DrawOrderEntryModel.class && EditorGlobals.editor.animateMode) {
            this.treeHierarchyHelper.dimAllNodes(this.treeHierarchyHelper.selectionHistory.getRootNodes());
            EditorGlobals.ui.imagePreviewTooltip.hideTooltip(true);
            Payload blockedPayload = new Payload();
            blockedPayload.setDragActor(this.treeHierarchyHelper.setupModeOnlyTooltip);
            return blockedPayload;
        }
        this.treeHierarchyHelper.isDragging = true;
        Payload payload = new Payload();
        payload.setObject(draggedNodes);
        Table dragPreviewTable = new Table(EditorGlobals.skin);
        dragPreviewTable.setBackground(EditorGlobals.skin.getDrawable("bg-drag"));
        dragPreviewTable.defaults().pad(-2.0f, 5.0f, 0.0f, 5.0f).left();
        payload.setDragActor(dragPreviewTable);
        for (ItemTreeNode draggedNode : draggedNodes) {
            Object draggedItem = draggedNode.getValue();
            this.treeHierarchyHelper.isReorderDrag = draggedItem instanceof DrawOrderEntryModel || draggedItem instanceof ConstraintModel || draggedItem instanceof SkeletonModel;
            if (draggedItem instanceof ImageFileItem) {
                ImageFileItem imageFileItem = (ImageFileItem)draggedItem;
                BoneModel bone = null;
                if (EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class)) {
                    bone = (BoneModel)EditorGlobals.editor.selectionMgr.selected.orderedItems().first();
                    if (bone.skeleton != imageFileItem.assetFolderNode.skeletonModel) {
                        bone = null;
                    }
                }
                if (bone == null) {
                    bone = imageFileItem.assetFolderNode.skeletonModel.bones.first();
                }
                imageFileItem.createAttachmentModel(bone);
            }
            ItemTreeNodeLabel label = (ItemTreeNodeLabel)draggedNode.getActor();
            String labelText = label.getText().toString();
            dragPreviewTable.add(labelText).row();
        }
        dragPreviewTable.pack();
        this.treePanel.saveAndSyncSelection();
        this.treeHierarchyHelper.restoreNodeColors();
        ItemTreeNode firstNode = draggedNodes.first();
        Object firstItem = firstNode.getValue();
        if (firstItem instanceof DrawOrderEntryModel) {
            this.treeHierarchyHelper.dimNodesOutsideSkeleton(this.treeHierarchyHelper.selectionHistory.getRootNodes(), ((DrawOrderEntryModel)firstItem).getActiveSkeleton());
        } else if (firstItem instanceof ConstraintModel) {
            this.treeHierarchyHelper.dimInvalidConstraintTargets(this.treeHierarchyHelper.selectionHistory.getRootNodes(), ((ConstraintModel)firstItem).skeleton, draggedNodes);
        } else {
            this.treeHierarchyHelper.dimInvalidTargets(this.treeHierarchyHelper.selectionHistory.getRootNodes(), payload);
        }
        this.repaintTask.cancel();
        Timer.schedule(this.repaintTask, EditorGlobals.ui.dragAndDrop.getDragTime() / 1000.0f);
        this.treeHierarchyHelper.selectionHistory.getSelection().setAll(draggedNodes);
        this.treePanel.refreshTree();
        EditorGlobals.ui.imagePreviewTooltip.hideTooltip(true);
        this.treePanel.setShowProperties(false);
        return payload;
    }

    @Override
    public void dragStop(InputEvent inputEvent, float x, float y, int pointer, Payload dragPayload, Target dropTarget) {
        this.treeHierarchyHelper.isDragging = false;
        this.treeHierarchyHelper.dropIndicator.setVisible(false);
        this.treeHierarchyHelper.restoreNodeColors();
        this.treePanel.syncSelectionState();
        this.treePanel.setShowProperties(true);
    }
}

