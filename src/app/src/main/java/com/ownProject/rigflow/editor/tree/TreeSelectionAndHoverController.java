package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.images.ImagePreviewTooltip;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

/**
 * Coordinates tree selection synchronization, scrolling, selection/hover highlighting, and hover image previews.
 */
final class TreeSelectionAndHoverController {
    private final TreePanel panel;
    private boolean isOverOverlay;
    private final OrderedSet<ItemTreeNode> lastSelectedNodes = new OrderedSet<>();

    TreeSelectionAndHoverController(TreePanel panel) {
        this.panel = panel;
    }

    void expandToSelection() {
        if (this.panel.uiSelection.items().size == 0) {
            return;
        }
        for (ItemTreeNode selectedNode : this.panel.uiSelection) {
            selectedNode.expandTo();
        }
    }

    void scrollToSelection(boolean forceScroll) {
        if (forceScroll || EditorGlobals.prefs.treeScroll) {
            if (this.panel.uiSelection.items().size > 0) {
                this.expandToSelection();
                this.panel.selectionHistory.invalidate();
                this.panel.selectionHistory.validate();
                this.scrollToNode(this.panel.uiSelection.first());
            }
        }
    }

    void saveAndSyncSelection() {
        this.panel.uiSelection.clear();
        this.panel.syncSelectionState();
    }

    void toggleItemSelection(Object item) {
        ItemTreeNode itemTreeNode = this.panel.selectionHistory.findNode(item);
        if (itemTreeNode == null) {
            return;
        }
        if (this.panel.uiSelection.contains(itemTreeNode)) {
            this.panel.uiSelection.remove(itemTreeNode);
        } else {
            this.panel.uiSelection.add(itemTreeNode);
            itemTreeNode.expandTo();
            this.scrollToNode(itemTreeNode);
        }
        this.panel.syncSelectionState();
    }

    boolean selectItem(Object item, boolean scroll) {
        if (item == null) {
            return false;
        }
        ItemTreeNode itemTreeNode = this.panel.selectionHistory.findNode(item);
        if (itemTreeNode == null) {
            return false;
        }
        this.selectNode(itemTreeNode, scroll);
        return true;
    }

    void selectNode(ItemTreeNode node, boolean scroll) {
        this.panel.uiSelection.set(node);
        node.expandTo();
        this.panel.syncSelectionState();
        if (scroll && EditorGlobals.prefs.treeScroll) {
            this.scrollToNode(node);
        }
    }

    void addSelectedNode(ItemTreeNode node) {
        this.panel.uiSelection.add(node);
    }

    ItemTreeNode addSelectedItem(Object item) {
        ItemTreeNode itemTreeNode = this.panel.selectionHistory.findNode(item);
        if (itemTreeNode != null) {
            this.addSelectedNode(itemTreeNode);
        }
        return itemTreeNode;
    }

    ItemTreeNode removeSelectedItem(Object item) {
        ItemTreeNode itemTreeNode = this.panel.selectionHistory.findNode(item);
        if (itemTreeNode != null) {
            this.panel.uiSelection.remove(itemTreeNode);
        }
        return itemTreeNode;
    }

    Object getFirstSelectedItem() {
        ItemTreeNode firstNode = this.panel.uiSelection.first();
        if (firstNode == null) {
            return null;
        }
        return firstNode.getValue();
    }

    Array getSelectedItems(Array output) {
        for (ItemTreeNode selectedNode : this.panel.uiSelection.toArray()) {
            output.add(selectedNode.getValue());
        }
        return output;
    }

    void selectOnly(Object item) {
        this.panel.uiSelection.clear();
        ItemTreeNode lastMatchedNode = null;
        if (item != null) {
            lastMatchedNode = this.panel.selectionHistory.findNode(this.selectVisibleItem(item));
        } else {
            Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                Object visibleItem = this.selectVisibleItem(selectedItems[j]);
                ItemTreeNode itemTreeNode = this.panel.selectionHistory.findNode(visibleItem);
                if (itemTreeNode == null) continue;
                lastMatchedNode = itemTreeNode;
            }
        }
        this.panel.syncSelectionState();
        if (lastMatchedNode != null) {
            this.panel.selectionHistory.invalidate();
            this.panel.selectionHistory.validate();
            if (EditorGlobals.prefs.treeScroll) {
                lastMatchedNode.expandTo();
                this.scrollToNode(lastMatchedNode);
            }
        }
    }

    private Object selectVisibleItem(Object item) {
        if (item == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        if (item instanceof AttachmentModel) {
            boolean showBones = true;
            boolean showSlots = true;
            if (EditorGlobals.prefs.treeFilters.notEmpty() && EditorGlobals.prefs.treeFilter) {
                showBones = EditorGlobals.prefs.treeFilters.contains("bones", false);
                showSlots = EditorGlobals.prefs.treeFilters.contains("slots", false);
            }
            ItemTreeNode attachmentNode = this.panel.selectionHistory.findNode(item);
            if (attachmentNode == null) {
                if (showSlots) {
                    item = showBones ? ((AttachmentModel)item).slot : ((AttachmentModel)item).slot.drawOrderPart;
                } else if (showBones) {
                    item = ((AttachmentModel)item).slot.bone;
                }
            }
        }
        if (item instanceof SlotModel && this.panel.selectionHistory.findNode(item) == null && this.panel.selectionHistory.findNode(((SlotModel)item).drawOrderPart) != null) {
            item = ((SlotModel)item).drawOrderPart;
        }
        this.addSelectedItem(item);
        return item;
    }

    void scrollToNode(ItemTreeNode node) {
        if (node.getTree() == null) {
            return;
        }
        this.panel.validate();
        this.panel.treeScrollPane.validate();
        ItemTreeNodeLabel nodeActor = (ItemTreeNodeLabel)node.getActor();
        float nodeY = nodeActor.getY() + 3.0f;
        float nodeHeight = nodeActor.getHeight() + 4.0f;
        float scrollY = this.panel.treeScrollPane.getScrollY();
        float viewportHeight = this.panel.treeScrollPane.getScrollHeight();
        float centeredY = this.panel.treeScrollPane.getMaxY() - nodeY + viewportHeight / 2.0f - nodeHeight / 2.0f;
        float minScrollY = centeredY - viewportHeight / 2.0f + Math.min(100.0f, viewportHeight / 6.0f);
        float maxScrollY = centeredY + viewportHeight / 2.0f - Math.min(100.0f, viewportHeight / 6.0f);
        if (scrollY < minScrollY) {
            scrollY = minScrollY;
        }
        if (scrollY > maxScrollY) {
            scrollY = maxScrollY;
        }
        this.panel.treeScrollPane.setScrollY(scrollY);
        float scrollX = this.panel.treeScrollPane.getScrollX();
        float nodeIndent = node.hasChildren() ? 36.0f : 20.0f;
        float nodeLeft = nodeActor.getX() - nodeIndent;
        float nodeWidth = nodeActor.getPrefWidth() + nodeIndent + 3.0f;
        float viewportWidth = this.panel.treeScrollPane.getScrollWidth();
        if (nodeLeft + nodeWidth > scrollX + viewportWidth) {
            scrollX = nodeLeft + nodeWidth - viewportWidth;
        }
        if (nodeLeft < scrollX) {
            scrollX = nodeLeft;
        }
        this.panel.treeScrollPane.setScrollX(MathUtils.clamp(scrollX, 0.0f, this.panel.treeScrollPane.getMaxX()));
    }

    void refreshTree() {
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel target = EditorGlobals.editor.project.skeletons.get(j);
            if (target.visible) {
                target.updateRuntimeSkeleton(false, true);
            }
            EditorGlobals.editor.updateSlotVisibility(target, false);
        }
        for (ItemTreeNode selectedNode : this.panel.uiSelection) {
            Object value = SelectionBox.resolvePickTarget(selectedNode.getValue(), false);
            if (value instanceof AttachmentModel && ((AttachmentModel)value).slot == null) {
                value = null;
            }
            if (value instanceof BoneModel || value instanceof IkConstraintModel || value instanceof TransformConstraintModel || value instanceof AttachmentModel) {
                EditorGlobals.actions.clearSelection();
                break;
            }
        }
        for (ItemTreeNode selectedNode : this.panel.uiSelection) {
            Object value = SelectionBox.resolvePickTarget(selectedNode.getValue(), false);
            if (value instanceof DrawOrderEntryModel) {
                value = ((DrawOrderEntryModel)value).slotModel;
            }
            if (value instanceof SlotModel) {
                SlotModel slot = (SlotModel)value;
                value = slot.getCurrentAttachment();
                if (value == null) {
                    value = slot.bone;
                }
            }
            if (value instanceof AttachmentModel) {
                AttachmentModel attachment = (AttachmentModel)value;
                if (!attachment.isCurrentAttachment()) {
                    value = attachment.slot.bone;
                } else if (value instanceof SkinPlaceholderModel) {
                    SkinPlaceholderModel placeholder = (SkinPlaceholderModel)value;
                    value = placeholder.getCurrentSkinAttachment();
                    if (value == null) {
                        value = placeholder.slot.bone;
                    }
                }
                if (!attachment.isViewportVisible(false, EditorGlobals.editor.animateMode)) {
                    value = attachment.slot == null ? null : attachment.slot.bone;
                }
            }
            if (value instanceof AttachmentModel) {
                if ((EditorGlobals.actions.selected.isEmpty() || EditorGlobals.actions.isSelectionOfType(value.getClass())) && !(EditorGlobals.editor.animateMode && (value instanceof RegionAttachmentModel || value instanceof PointAttachmentModel))) {
                    EditorGlobals.actions.selected.add(value, 0);
                }
            }
            if (EditorGlobals.actions.selected.isEmpty() || EditorGlobals.actions.isSelectionOfType(BoneModel.class)) {
                Object bone = SelectionBox.resolveBone(value);
                if (bone instanceof BoneModel) {
                    EditorGlobals.actions.selected.add(bone, 0);
                }
            }
        }
        EditorGlobals.actions.onSelectionChanged();
        EditorGlobals.ui.updateToolbar();
        this.panel.syncSelectionState();
    }

    Array<SkeletonModel> getSelectedSkeletons() {
        Array<SkeletonModel> result = new Array<>();
        for (ItemTreeNode selectedNode : this.panel.uiSelection) {
            SkeletonModel skeleton = EditorGlobals.findParentSkeleton(selectedNode);
            if (skeleton == null || result.contains(skeleton, true)) continue;
            result.add(skeleton);
        }
        return result;
    }

    void updateSelectionHighlights() {
        OrderedSet<ItemTreeNode> selectedNodes = this.panel.uiSelection.items();
        if (!selectedNodes.equals(this.lastSelectedNodes)) {
            this.lastSelectedNodes.clear(1024);
            this.lastSelectedNodes.addAll((ObjectSet<ItemTreeNode>)selectedNodes);
            this.clearHighlights(false);
            for (ItemTreeNode itemTreeNode : selectedNodes) {
                Object value = itemTreeNode.getValue();
                if (value instanceof ConstraintModel) {
                    ConstraintModel constraintModel = (ConstraintModel)value;
                    this.addHighlight(false, constraintModel.getTarget());
                    for (BoneModel bone : constraintModel.getBones()) {
                        this.addHighlight(false, bone);
                    }
                    continue;
                }
                if (value instanceof MeshAttachmentModel) {
                    MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)value;
                    if (meshAttachmentModel.isLinkedMesh()) {
                        this.addHighlight(false, meshAttachmentModel.parentMesh);
                    }
                    for (MeshAttachmentModel mesh : meshAttachmentModel.linkedMeshes) {
                        this.addHighlight(false, mesh);
                    }
                    continue;
                }
                if (value instanceof BoneModel) {
                    BoneModel boneModel = (BoneModel)value;
                    for (IkConstraintModel ikConstraint : boneModel.constrainingIkConstraints) {
                        this.addHighlight(false, ikConstraint);
                    }
                    for (IkConstraintModel ikConstraint : boneModel.targetingIkConstraints) {
                        this.addHighlight(false, ikConstraint);
                    }
                    for (TransformConstraintModel transformConstraint : boneModel.targetingTransformConstraints) {
                        this.addHighlight(false, transformConstraint);
                    }
                    for (PathConstraintModel bonePathConstraint : boneModel.constrainingPathConstraints) {
                        this.addHighlight(false, bonePathConstraint);
                    }
                    continue;
                }
                if (value instanceof SlotModel) {
                    SlotModel slotModel = (SlotModel)value;
                    this.addHighlight(false, slotModel.drawOrderPart);
                    int constraintCount = slotModel.skeleton.pathConstraints.size;
                    for (int j = 0; j < constraintCount; ++j) {
                        PathConstraintModel pathConstraint = slotModel.skeleton.pathConstraints.get(j);
                        if (pathConstraint.targetSlot != slotModel) continue;
                        this.addHighlight(false, pathConstraint);
                    }
                    continue;
                }
                if (value instanceof PathAttachmentModel) {
                    SlotModel slot = ((PathAttachmentModel)value).slot;
                    int constraintCount = slot.skeleton.pathConstraints.size;
                    for (int j = 0; j < constraintCount; ++j) {
                        PathConstraintModel pathConstraint = slot.skeleton.pathConstraints.get(j);
                        if (pathConstraint.targetSlot != slot) continue;
                        this.addHighlight(false, pathConstraint);
                    }
                    continue;
                }
                if (!(value instanceof DrawOrderEntryModel)) continue;
                this.addHighlight(false, ((DrawOrderEntryModel)value).slotModel);
            }
        }
    }

    void updateHoveredNode() {
        boolean isReorderDrag = false;
        if (EditorGlobals.ui.dragAndDrop.isDragging()) {
            if (!EditorGlobals.ui.dragAndDrop.isDragValid()) {
                return;
            }
            isReorderDrag = this.panel.treeHierarchyHelper.isReorderDrag;
            if (isReorderDrag && this.panel.treeHierarchyHelper.dropIndicator.isVisible()) {
                return;
            }
        }
        this.isOverOverlay = false;
        Vector2 cursorPos = EditorGlobals.stage.screenToStageCoordinates(EditorGlobals.tempVec2(Gdx.input.getX(), Gdx.input.getY()));
        this.panel.validate();
        Actor hitActor = EditorGlobals.stage.hit(cursorPos.x, cursorPos.y, true);
        if (hitActor == null || !this.panel.treeBackgroundTable.isAscendantOf(hitActor)) {
            return;
        }
        this.panel.treeBackgroundTable.stageToLocalCoordinates(cursorPos);
        if (EditorGlobals.ui.isDialogOpen() || !(cursorPos.x >= 0.0f) || !(cursorPos.x < this.panel.treeBackgroundTable.getWidth() - this.panel.treeScrollPane.getScrollBarWidth()) || !(cursorPos.y >= this.panel.treeScrollPane.getScrollBarHeight()) || !(cursorPos.y < this.panel.treeBackgroundTable.getHeight())) {
            return;
        }
        this.panel.treeBackgroundTable.localToDescendantCoordinates(this.panel.selectionHistory, cursorPos);
        ItemTreeNode hoveredNode = (ItemTreeNode)this.panel.selectionHistory.getNodeAt(cursorPos.y);
        if (hoveredNode == null || EditorGlobals.ui.dragAndDrop.isDragging() && !(cursorPos.x >= 0.0f)) {
            return;
        }
        if (isReorderDrag && hoveredNode.getValue() instanceof ConstraintModel) {
            return;
        }
        float labelAlpha = ((ItemTreeNodeLabel)hoveredNode.getActor()).getColor().a;
        if (labelAlpha == 1.0f || labelAlpha == 0.51f) {
            this.isOverOverlay = cursorPos.x < 0.0f;
            this.panel.selectionHistory.setOverNode(hoveredNode);
        }
    }

    void updateHoverPreviewTooltip() {
        if (EditorGlobals.ui.dragAndDrop.isDragging() && this.panel.treeHierarchyHelper.isReorderDrag) {
            return;
        }
        ItemTreeNode overNode = (ItemTreeNode)this.panel.selectionHistory.getOverNode();
        boolean shouldHidePreview = true;
        if (overNode != null && !overNode.visibilityWidget.clickListener.isOver() && !overNode.keyButton.clickListener.isOver()) {
            Object previewTarget = overNode.getValue();
            float delayScale = (previewTarget instanceof ImageFileItem) ? 1.0f : 1.6f;
            if (previewTarget instanceof DrawOrderEntryModel) {
                previewTarget = ((DrawOrderEntryModel)previewTarget).slotModel;
            }
            if (previewTarget instanceof SlotModel) {
                previewTarget = ((SlotModel)previewTarget).getCurrentAttachment();
            }
            if (previewTarget instanceof SkinPlaceholderModel) {
                previewTarget = ((SkinPlaceholderModel)previewTarget).getCurrentSkinAttachment();
            }
            if (previewTarget instanceof RegionAttachmentModel) {
                previewTarget = ((RegionAttachmentModel)previewTarget).imageFileItem;
            }
            if (previewTarget instanceof MeshAttachmentModel) {
                previewTarget = ((MeshAttachmentModel)previewTarget).imageFileItem;
            }
            if (previewTarget instanceof ImageFileItem) {
                int depth = 0;
                Node<?, ?, ?> ancestor = overNode;
                do {
                    ++depth;
                    ancestor = ancestor.getParent();
                } while (ancestor != null);
                Vector2 tooltipStagePos = this.panel.selectionHistory.localToStageCoordinates(EditorGlobals.tempVec2(depth * this.panel.selectionHistory.getIndentSpacing(), ((ItemTreeNodeLabel)overNode.getActor()).getY()));
                ImagePreviewTooltip previewTooltip = EditorGlobals.ui.imagePreviewTooltip;
                ImageFileItem imageFile = (ImageFileItem)previewTarget;
                if (Editor.window.isInsideWindow() && !EditorGlobals.editor.isPlayingAnimation() && !EditorGlobals.editor.selectionMgr.selectionBox.isPressed) {
                    previewTooltip.anchor.set(tooltipStagePos);
                    if (previewTooltip.imageFileItem != imageFile) {
                        if (previewTooltip.imageFileItem != null && previewTooltip.imageFileItem != imageFile) {
                            imageFile.folderNode.skeletonModel.tooltipImage = null;
                        }
                        if (!previewTooltip.hasParent() || previewTooltip.isLoading && imageFile != previewTooltip.imageFileItem) {
                            EditorGlobals.stage.addActor(previewTooltip);
                            previewTooltip.getColor().a = 0.0f;
                            previewTooltip.isLoading = true;
                            previewTooltip.clearActions();
                            float showDelay = EditorGlobals.advancedPrefs.tooltips ? 1.4f * delayScale : 9999.0f;
                            previewTooltip.addAction(Actions.sequence(Actions.delay(showDelay), previewTooltip.action, Actions.fadeIn(0.4f, Interpolation.fade)));
                        } else if (imageFile != previewTooltip.imageFileItem) {
                            imageFile.folderNode.skeletonModel.tooltipImage = imageFile;
                            if (previewTooltip.isHidden) {
                                previewTooltip.clearActions();
                                previewTooltip.addAction(Actions.sequence(previewTooltip.action, Actions.fadeIn(0.4f, Interpolation.fade)));
                            } else {
                                previewTooltip.addAction(previewTooltip.action);
                            }
                        }
                        previewTooltip.isHidden = false;
                        previewTooltip.imageFileItem = imageFile;
                    }
                }
                shouldHidePreview = false;
            }
        }
        if (shouldHidePreview) {
            EditorGlobals.ui.imagePreviewTooltip.hideTooltip(false);
        }
    }

    Object getOverItem() {
        Object overItem = this.panel.selectionHistory.getOverValue();
        if (overItem == this.panel.activePropertyItem) {
            return null;
        }
        if (overItem != null) {
            this.panel.activePropertyItem = null;
        }
        if (overItem instanceof DrawOrderEntryModel) {
            return ((DrawOrderEntryModel)overItem).slotModel;
        }
        return overItem;
    }

    AttachmentModel getOverAttachment() {
        Object overItem = this.getOverItem();
        if (overItem instanceof SlotModel) {
            overItem = ((SlotModel)overItem).getCurrentAttachment();
        }
        if (EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
            overItem = ((MeshEditMode)EditorGlobals.editor.selectionMgr).meshAttachmentModel;
        }
        if (!(overItem instanceof AttachmentModel)) {
            return null;
        }
        AttachmentModel attachmentModel = (AttachmentModel)overItem;
        if (this.isOverOverlay && !attachmentModel.isCurrentAttachment()) {
            return null;
        }
        if (attachmentModel instanceof SkinPlaceholderModel) {
            attachmentModel = ((SkinPlaceholderModel)attachmentModel).getSkinAttachment();
        }
        if (attachmentModel != null && attachmentModel.hasSkinPlaceholder() && attachmentModel.skin != attachmentModel.getActiveSkeleton().skin) {
            return null;
        }
        ImageFileItem imageFile = null;
        if (attachmentModel instanceof RegionAttachmentModel) {
            imageFile = ((RegionAttachmentModel)attachmentModel).imageFileItem;
        } else if (attachmentModel instanceof MeshAttachmentModel) {
            imageFile = ((MeshAttachmentModel)attachmentModel).imageFileItem;
        }
        if (imageFile == null) {
            return attachmentModel;
        }
        if (EditorGlobals.ui.assetManager.isLoaded(imageFile.loadedPath)) {
            return attachmentModel;
        }
        return null;
    }

    void clearHighlights(boolean isHover) {
        UnstableOrderedSet<UndoableModel> targetSet = isHover ? this.panel.hoverHighlightedModels : this.panel.selectionHighlightedModels;
        for (UndoableModel item : targetSet) {
            ItemTreeNode itemTreeNode = item.getItemTreeNode(true);
            if (itemTreeNode == null) continue;
            itemTreeNode.isHighlighted = false;
        }
        targetSet.clear(1024);
        if (isHover) {
            for (UndoableModel item : this.panel.selectionHighlightedModels) {
                ItemTreeNode itemTreeNode = item.getItemTreeNode(true);
                if (itemTreeNode == null) continue;
                itemTreeNode.isHighlighted = true;
            }
        }
    }

    void addHighlight(boolean isHover, UndoableModel model) {
        UnstableOrderedSet<UndoableModel> targetSet;
        if (isHover) {
            targetSet = this.panel.hoverHighlightedModels;
            if (this.panel.hoverHighlightedModels.isEmpty()) {
                for (UndoableModel selectedModel : this.panel.selectionHighlightedModels) {
                    ItemTreeNode itemTreeNode = selectedModel.getItemTreeNode(true);
                    if (itemTreeNode == null) continue;
                    itemTreeNode.isHighlighted = false;
                }
            }
        } else {
            targetSet = this.panel.selectionHighlightedModels;
        }
        targetSet.add(model);
        ItemTreeNode node = model.getItemTreeNode(true);
        if (node != null) {
            node.isHighlighted = true;
        }
    }
}
