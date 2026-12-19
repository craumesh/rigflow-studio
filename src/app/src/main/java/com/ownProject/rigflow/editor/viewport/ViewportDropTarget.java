package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreeHierarchyEditHelper;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class ViewportDropTarget extends Target {
    private DroppedImageLayout imageLayout;
    private TreePanel treePanel;
    private TreeHierarchyEditHelper treeHierarchyHelper;

    public ViewportDropTarget(TreeHierarchyEditHelper treeHierarchyHelper, Actor actor, TreePanel treePanel) {
        super(actor);
        this.treeHierarchyHelper = treeHierarchyHelper;
        this.treePanel = treePanel;
        this.imageLayout = new DroppedImageLayout();
    }

    @Override
    public boolean drag(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
        if (dragSource.getActor() != this.treeHierarchyHelper.selectionHistory) {
            return false;
        }
        if (dragPayload.getObject() == null) {
            return false;
        }
        Vector2 stageCoords = EditorGlobals.ui.topBar.localToStageCoordinates(EditorGlobals.tempVec2(x, y));
        if (EditorGlobals.stage.hit(stageCoords.x, stageCoords.y, true) != null) {
            this.reset(dragSource, dragPayload);
            return false;
        }
        this.imageLayout.items.clear();
        Array<ItemTreeNode> draggedNodes = (Array)dragPayload.getObject();
        for (ItemTreeNode itemTreeNode : draggedNodes) {
            Object value = itemTreeNode.getValue();
            if (!(value instanceof ImageFileItem)) {
                return false;
            }
            ImageFileItem imageFileItem = (ImageFileItem)value;
            SkeletonModel skeleton = imageFileItem.folderNode.skeletonModel;
            if (!skeleton.slots.contains(imageFileItem.regionAttachmentModel.slot, true)) {
                imageFileItem.regionAttachmentModel.slot.name = EditorGlobals.uniqueName("__drag", skeleton.slots, null);
                skeleton.attachments.add(imageFileItem.regionAttachmentModel);
                EditorGlobals.sort.sort(skeleton.attachments, ModelComparator.naturalNameComparator);
                skeleton.slots.add(imageFileItem.regionAttachmentModel.slot);
                skeleton.drawOrder.add(imageFileItem.regionAttachmentModel.slot);
            }
            float itemHeight = imageFileItem.regionAttachmentModel.height;
            float itemWidth = imageFileItem.regionAttachmentModel.width;
            DroppedImageLayoutItem layoutItem = new DroppedImageLayoutItem();
            layoutItem.imageFileItem = imageFileItem;
            layoutItem.width = itemWidth;
            layoutItem.height = itemHeight;
            this.imageLayout.items.add(layoutItem);
        }
        float spacing = Math.round(5.0f * EditorGlobals.advancedPrefs.getBoneScaleFactor());
        float maxRowWidth = Math.round(740.0f * EditorGlobals.advancedPrefs.getBoneScaleFactor());
        DroppedImageLayout layout = this.imageLayout;
        if (!layout.items.isEmpty()) {
            DroppedImageLayout.sort.sort(layout.items, DroppedImageLayout.comparator);
            float minWidth = Integer.MAX_VALUE;
            for (DroppedImageLayoutItem item : layout.items) {
                minWidth = Math.min(minWidth, item.width);
            }
            while (true) {
                if (maxRowWidth < minWidth) {
                    maxRowWidth = minWidth;
                }
                float curX = 0.0f;
                float curY = 0.0f;
                float rowHeight = 0.0f;
                float totalWidth = 0.0f;
                for (DroppedImageLayoutItem entry : layout.items) {
                    if (curX + entry.width > maxRowWidth) {
                        curX = 0.0f;
                        curY -= rowHeight + spacing;
                        rowHeight = 0.0f;
                    }
                    entry.offsetX = curX;
                    entry.offsetY = curY;
                    if (layout.items.size > 1) {
                        entry.offsetX += entry.width / 2.0f;
                        entry.offsetY -= entry.height / 2.0f;
                    }
                    curX += entry.width + spacing;
                    totalWidth = Math.max(totalWidth, curX);
                    rowHeight = Math.max(rowHeight, entry.height);
                }
                if (-curY + rowHeight > totalWidth || maxRowWidth <= minWidth) break;
                maxRowWidth *= 0.75f;
            }
        }
        Vector2 screenCoords = EditorGlobals.stage.stageToScreenCoordinates(stageCoords);
        Vector2 worldCoords = EditorGlobals.editor.screenToWorld(screenCoords.x, screenCoords.y);
        Vector2 localCoords = new Vector2();
        for (DroppedImageLayoutItem placedItem : layout.items) {
            ImageFileItem data = (ImageFileItem)placedItem.imageFileItem;
            localCoords.set(worldCoords);
            Editor.worldToLocal(data.regionAttachmentModel.slot.bone, localCoords);
            data.regionAttachmentModel.x = localCoords.x + placedItem.offsetX;
            data.regionAttachmentModel.y = localCoords.y + placedItem.offsetY;
        }
        return true;
    }

    @Override
    public void reset(Source dragSource, Payload dragPayload) {
        if (dragSource.getActor() != this.treeHierarchyHelper.selectionHistory) {
            return;
        }
        if (dragPayload.getObject() == null) {
            return;
        }
        Array<ItemTreeNode> draggedNodes = (Array)dragPayload.getObject();
        for (ItemTreeNode itemTreeNode : draggedNodes) {
            Object value = itemTreeNode.getValue();
            if (!(value instanceof ImageFileItem)) {
                return;
            }
            ImageFileItem imageFileItem = (ImageFileItem)value;
            if (imageFileItem.regionAttachmentModel == null) {
                return;
            }
            SkeletonModel skeletonModel = imageFileItem.folderNode.skeletonModel;
            skeletonModel.attachments.removeValue(imageFileItem.regionAttachmentModel, true);
            skeletonModel.slots.removeValue(imageFileItem.regionAttachmentModel.slot, true);
            skeletonModel.drawOrder.removeValue(imageFileItem.regionAttachmentModel.slot, true);
        }
    }

    @Override
    public void drop(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
        Array<ItemTreeNode> droppedNodes = (Array)dragPayload.getObject();
        new StringBuilder(32);
        DiagnosticContext.addBreadcrumb("dnd|viewport " + DiagnosticContext.summarizeNodeTypes(droppedNodes));
        ImageFileItem firstItem = (ImageFileItem)droppedNodes.first().getValue();
        SkeletonModel skeleton = firstItem.folderNode.skeletonModel;
        for (ItemTreeNode itemTreeNode : droppedNodes) {
            ImageFileItem imageFileItem = (ImageFileItem)itemTreeNode.getValue();
            skeleton.attachments.removeValue(imageFileItem.regionAttachmentModel, true);
            skeleton.slots.removeValue(imageFileItem.regionAttachmentModel.slot, true);
            skeleton.drawOrder.removeValue(imageFileItem.regionAttachmentModel.slot, true);
        }
        UndoManager.beginGroup();
        UndoManager.record(skeleton.attachments);
        UndoManager.record(skeleton.slots);
        UndoManager.record(skeleton.drawOrder);
        for (ItemTreeNode addedNode : droppedNodes) {
            ImageFileItem addedItem = (ImageFileItem)addedNode.getValue();
            skeleton.attachments.add(addedItem.regionAttachmentModel);
            EditorGlobals.refreshItemName(addedItem.regionAttachmentModel);
            skeleton.slots.add(addedItem.regionAttachmentModel.slot);
            skeleton.drawOrder.add(addedItem.regionAttachmentModel.slot);
            RegionAttachmentModel regionAttachment = addedItem.regionAttachmentModel;
            addedItem.regionAttachmentModel.name = EditorGlobals.uniqueName(regionAttachment.getImagePath(), regionAttachment.getActiveSkeleton().attachments, regionAttachment.slot);
            regionAttachment.setImagePath(regionAttachment.getImagePath());
            addedItem.regionAttachmentModel.slot.name = EditorGlobals.uniqueName(regionAttachment.name, skeleton.slots, null);
        }
        this.treePanel.uiSelection.clear();
        this.treePanel.rebuildSkeletonTree(skeleton);
        for (ItemTreeNode expandedNode : droppedNodes) {
            ImageFileItem expandedItem = (ImageFileItem)expandedNode.getValue();
            ItemTreeNode itemTreeNode = this.treePanel.addSelectedItem(expandedItem.regionAttachmentModel);
            if (itemTreeNode != null) {
                itemTreeNode.expandTo();
            }
            expandedItem.regionAttachmentModel = null;
        }
        this.treePanel.syncSelectionState();
        this.treePanel.refreshTree();
    }
}

