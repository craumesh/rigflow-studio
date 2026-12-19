package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

/**
 * Validates tree drag-and-drop targets, manages visual drop indicators and row dimming, and computes reorder indices.
 */
final class TreeDropValidator {
    private final TreeHierarchyEditHelper helper;
    private final TreePanel treePanel;

    TreeDropValidator(TreeHierarchyEditHelper helper, TreePanel treePanel) {
        this.helper = helper;
        this.treePanel = treePanel;
    }

    static boolean canDropBoneOrSlot(Object dragged, Object target, boolean targetInsideSkinsNode) {
        if (target == dragged) {
            return false;
        }
        if (dragged instanceof SlotModel) {
            if (!(target instanceof BoneModel)) {
                return false;
            }
            SlotModel draggedSlot = (SlotModel)dragged;
            BoneModel targetBone = (BoneModel)target;
            return draggedSlot.bone != targetBone;
        }
        if (dragged instanceof BoneModel) {
            BoneModel draggedBone = (BoneModel)dragged;
            if (target instanceof SkinModel) {
                SkinModel targetSkin = (SkinModel)target;
                if (draggedBone.skeleton != targetSkin.skeleton) {
                    return false;
                }
                return !targetSkin.bones.contains(draggedBone, true);
            }
            if (!(target instanceof BoneModel)) {
                return false;
            }
            BoneModel newParent = (BoneModel)target;
            if (targetInsideSkinsNode) {
                return false;
            }
            return draggedBone.parent != newParent;
        }
        return false;
    }

    static boolean canDropFolder(TreeFolderModel draggedFolder, Object target, Array<TreeFolderModel> draggedFolders, boolean isSameParent) {
        if (isSameParent && target == draggedFolder.treeFolderModel) {
            return false;
        }
        TreeFolderModel parentFolder = draggedFolder.getRoot();
        if (target == parentFolder.treeNodeModel) {
            target = parentFolder;
        }
        if (!(target instanceof TreeFolderModel)) {
            return false;
        }
        TreeFolderModel targetFolder = (TreeFolderModel)target;
        if (targetFolder.getRoot() != parentFolder) {
            return false;
        }
        for (int i = 0; i < draggedFolders.size; ++i) {
            TreeFolderModel nodeFolder = draggedFolders.get(i);
            if (targetFolder.isDescendantOf(nodeFolder)) {
                return false;
            }
            if (targetFolder.findFolder(nodeFolder.name) != null) {
                return false;
            }
        }
        return true;
    }

    static boolean canDropHierarchyItem(HierarchyModel hierarchyModel, Object target, Array<HierarchyModel> draggedItems, boolean isSameFolderParent) {
        TreeFolderModel folder = hierarchyModel.getFolder();
        if (isSameFolderParent && target == folder) {
            return false;
        }
        TreeFolderModel rootFolder = hierarchyModel.getFolder().getRoot();
        if (target == rootFolder.treeNodeModel) {
            return !isSameFolderParent || !folder.isRoot();
        }
        if (!(target instanceof TreeFolderModel)) {
            return false;
        }
        TreeFolderModel treeFolderModel = (TreeFolderModel)target;
        if (treeFolderModel.getRoot() != rootFolder) {
            return false;
        }
        for (int i = 0; i < draggedItems.size; ++i) {
            if (treeFolderModel.findItem(draggedItems.get(i).getItemName()) != null) {
                return false;
            }
        }
        return true;
    }

    static void applyReorderInsertion(Array order, Object dragged, Object target, int offset, Array<Object> allDraggedValues) {
        order.removeValue(dragged, true);
        int insertIdx = order.indexOf(target, true) + offset;
        boolean skippedDragged = true;
        while (skippedDragged && insertIdx > 0) {
            skippedDragged = false;
            int draggedCount = allDraggedValues.size;
            for (int i = 0; i < draggedCount && insertIdx > 0; ++i) {
                Object item = allDraggedValues.get(i);
                if (item == order.get(insertIdx - 1)) {
                    --insertIdx;
                    skippedDragged = true;
                    break;
                }
            }
        }
        order.insert(insertIdx, dragged);
    }

    void dimInvalidTargets(Array<ItemTreeNode> nodes, Payload dragPayload) {
        ItemTreeNode curNode = (ItemTreeNode)((Array)dragPayload.getObject()).first();
        boolean isSkeletonDrag = curNode.getValue() instanceof SkeletonModel;
        for (ItemTreeNode child : nodes) {
            Actor actor = child.getActor();
            if (!this.validateDrop(actor.getY(), dragPayload, false)) {
                actor.getColor().a = 0.5f;
            } else if (actor.getColor().r == TreePanel.dimmedTextColor.r) {
                actor.getColor().set(0.99f, 0.99f, 0.99f, 1.0f);
            }
            if (isSkeletonDrag) {
                Color color = actor.getColor();
                color.a = child.getValue() instanceof SkeletonModel ? 1.0f : 0.5f;
            }
            this.dimInvalidTargets(child.getChildren(), dragPayload);
        }
    }

    void dimAllNodes(Array<ItemTreeNode> nodes) {
        for (ItemTreeNode node : nodes) {
            ((ItemTreeNodeLabel)node.getActor()).getColor().a = 0.5f;
            this.dimAllNodes(node.getChildren());
        }
    }

    void dimNodesOutsideSkeleton(Array<ItemTreeNode> nodes, SkeletonModel skeleton) {
        for (ItemTreeNode child : nodes) {
            Object value = child.getValue();
            if (!(value instanceof DrawOrderEntryModel) || ((DrawOrderEntryModel)value).getActiveSkeleton() != skeleton) {
                ((ItemTreeNodeLabel)child.getActor()).getColor().a = 0.5f;
            }
            this.dimNodesOutsideSkeleton(child.getChildren(), skeleton);
        }
    }

    void dimInvalidConstraintTargets(Array<ItemTreeNode> nodes, SkeletonModel skeleton, Array<ItemTreeNode> draggedNodes) {
        for (ItemTreeNode current : nodes) {
            Object value = current.getValue();
            boolean isValid = false;
            if (value instanceof ConstraintModel) {
                isValid = ((ConstraintModel)value).skeleton == skeleton;
            } else if (value instanceof SkinModel) {
                SkinModel skinModel = (SkinModel)value;
                if (skinModel.skeleton == skeleton) {
                    for (ItemTreeNode node : draggedNodes) {
                        if (!skinModel.constraints.contains((ConstraintModel)node.getValue(), true)) {
                            isValid = true;
                            break;
                        }
                    }
                }
            }
            if (!isValid) {
                ((ItemTreeNodeLabel)current.getActor()).getColor().a = 0.5f;
            }
            this.dimInvalidConstraintTargets(current.getChildren(), skeleton, draggedNodes);
        }
    }

    void restoreNodeColors() {
        for (Actor actor : this.helper.selectionHistory.getChildren()) {
            if (actor == this.helper.dropIndicator) continue;
            if (actor.getColor().r == 0.99f) {
                actor.getColor().set(TreePanel.dimmedTextColor);
                continue;
            }
            actor.getColor().a = 1.0f;
        }
    }

    boolean validateDrop(float y, Payload dragPayload, boolean notifyPayload) {
        this.helper.dropIndicator.setVisible(false);
        Array<ItemTreeNode> draggedNodes = (Array)dragPayload.getObject();
        if (draggedNodes == null) {
            return false;
        }
        int count = draggedNodes.size;
        for (int j = 0; j < count; ++j) {
            ItemTreeNode draggedNode = draggedNodes.get(j);
            if (draggedNode == null) {
                return false;
            }
            Object dragged = draggedNode.getValue();
            int yOffset = 0;
            if (dragged instanceof DrawOrderEntryModel) {
                yOffset = 10;
            } else if (dragged instanceof ConstraintModel) {
                yOffset = 10;
            } else if (dragged instanceof SkeletonModel) {
                yOffset = -10;
            }
            this.helper.targetNode = (ItemTreeNode)this.helper.selectionHistory.getNodeAt(y + yOffset);
            this.helper.topTargetNode = null;
            if (this.helper.targetNode == null) {
                if (dragged instanceof SkeletonModel) {
                    float minY = Integer.MAX_VALUE;
                    for (Actor actor : this.helper.selectionHistory.getChildren()) {
                        minY = Math.min(minY, actor.getY());
                    }
                    if (Math.abs(y - minY) < 10.0f) {
                        this.helper.targetNode = (ItemTreeNode)this.helper.selectionHistory.getNodeAt(minY);
                    }
                    this.helper.topTargetNode = this.helper.targetNode;
                }
                if (this.helper.targetNode == null) {
                    return false;
                }
            }
            Actor targetActor = this.helper.targetNode.getActor();
            if (!this.canDrop(notifyPayload ? dragPayload : null, targetActor, draggedNode, dragged, this.helper.targetNode.getValue(), draggedNodes)) {
                return false;
            }
        }
        return true;
    }

    boolean canDrop(Payload dragPayload, Actor targetActor, ItemTreeNode draggedNode, Object dragged, Object target, Array<ItemTreeNode> draggedNodes) {
        if (dragged instanceof ConstraintModel) {
            ConstraintModel constraintModel = (ConstraintModel)dragged;
            SkeletonModel constraintSkeleton = constraintModel.skeleton;
            Array<ConstraintModel> constraints = constraintSkeleton.constraints;
            if (this.helper.originalConstraints == null) {
                this.helper.originalConstraints = new Array<>(constraints);
            }
            ItemTreeNode parentNode = (ItemTreeNode)draggedNode.getParent();
            if (!(parentNode.getValue() instanceof SkinModel) && this.checkReorder(targetActor, draggedNode, dragged, target, draggedNodes, constraintSkeleton, ConstraintModel.class, constraints, this.helper.originalConstraints, target == constraintSkeleton.constraintsNode, false)) {
                return true;
            }
            if (target instanceof SkinModel) {
                SkinModel skinModel = (SkinModel)target;
                if (constraintModel.skeleton != skinModel.skeleton) {
                    return false;
                }
                return !skinModel.constraints.contains(constraintModel, true);
            }
            return false;
        }
        if (dragged instanceof DrawOrderEntryModel) {
            SlotModel slot = ((DrawOrderEntryModel)dragged).slotModel;
            SkeletonModel slotSkeleton = slot.skeleton;
            Array<SlotModel> drawOrder = slotSkeleton.getActiveDrawOrder();
            if (this.helper.originalDrawOrder == null) {
                this.helper.originalDrawOrder = new Array<>(drawOrder);
            }
            boolean isReordered = this.checkReorder(targetActor, draggedNode, dragged, target, draggedNodes, slotSkeleton, DrawOrderEntryModel.class, drawOrder, this.helper.originalDrawOrder, target == slotSkeleton.drawOrderNode || target == slotSkeleton.slotsNode, true);
            AnimationKeyStateManager.refreshDrawOrderState(slot.skeleton);
            return isReordered;
        }
        if (dragged instanceof SkeletonModel) {
            if (this.helper.topTargetNode == null && !(target instanceof SkeletonModel)) {
                return false;
            }
            boolean showIndicator = true;
            if (draggedNodes.size == 1) {
                while (this.helper.targetNode.getParent() != null) {
                    this.helper.targetNode = (ItemTreeNode)this.helper.targetNode.getParent();
                }
                target = this.helper.targetNode.getValue();
                if (target == dragged) {
                    showIndicator = false;
                }
                if (this.helper.topTargetNode == null) {
                    int skeletonIndex = EditorGlobals.editor.project.skeletons.indexOf((SkeletonModel)target, true);
                    if (skeletonIndex < EditorGlobals.editor.project.skeletons.size - 1 && EditorGlobals.editor.project.skeletons.get(skeletonIndex + 1) == dragged) {
                        showIndicator = false;
                    }
                }
            }
            if (showIndicator) {
                this.helper.dropIndicator.setVisible(true);
                float offsetY = this.treePanel.treeScrollPane.isScrollX() ? 5.0f : 0.0f;
                Actor actor;
                if (this.helper.topTargetNode != null) {
                    actor = this.helper.topTargetNode.getActor();
                    offsetY -= 5.0f;
                } else {
                    actor = this.helper.targetNode.getActor();
                    offsetY += EditorGlobals.lineHeight + 5.0f;
                }
                this.helper.dropIndicator.setBounds(5.0f, Math.min(actor.getY() + offsetY, this.helper.selectionHistory.getHeight() - 2.0f), this.helper.selectionHistory.getWidth() - 9.0f, 2.0f);
            }
            return true;
        }
        if (target == dragged) {
            return false;
        }
        if (dragged instanceof SlotModel) {
            return canDropBoneOrSlot(dragged, target, false);
        }
        if (dragged instanceof BoneModel) {
            boolean targetInsideSkinsNode = false;
            if (target instanceof BoneModel) {
                BoneModel newParent = (BoneModel)target;
                ItemTreeNode ancestor = (ItemTreeNode)this.helper.targetNode.getParent();
                while (ancestor != null) {
                    if (ancestor.getValue() == newParent.skeleton.skinsNode) {
                        targetInsideSkinsNode = true;
                        break;
                    }
                    ancestor = (ItemTreeNode)ancestor.getParent();
                }
            }
            return canDropBoneOrSlot(dragged, target, targetInsideSkinsNode);
        }
        if (dragged instanceof AudioFileItem) {
            AudioFileItem audioFileItem = (AudioFileItem)dragged;
            if (target instanceof EventModel) {
                if (draggedNodes.size > 1) {
                    return false;
                }
                if (((EventModel)target).skeleton != audioFileItem.folderNode.skeletonModel) {
                    return false;
                }
            } else if (target != audioFileItem.folderNode.skeletonModel.eventsNode) {
                return false;
            }
            return true;
        }
        if (dragged instanceof ImageFileItem) {
            ImageFileItem imageFileItem = (ImageFileItem)dragged;
            if (imageFileItem.folderNode.skeletonModel != EditorGlobals.getActiveSkeleton(target)) {
                return false;
            }
            dragged = imageFileItem.regionAttachmentModel;
        }
        if (dragged instanceof AttachmentModel) {
            AttachmentModel draggedAttachment = (AttachmentModel)dragged;
            if (target instanceof DrawOrderEntryModel) {
                target = ((DrawOrderEntryModel)target).slotModel;
            }
            if (target instanceof SlotModel) {
                SlotModel targetSlot = (SlotModel)target;
                if (!draggedAttachment.hasSkinPlaceholder() && draggedAttachment.slot == targetSlot) {
                    return false;
                }
            } else if (!(target instanceof BoneModel)) {
                if (target instanceof SkinPlaceholderModel) {
                    if (draggedNodes.size != 1) {
                        return false;
                    }
                    SkinPlaceholderModel placeholder = (SkinPlaceholderModel)target;
                    SkeletonModel targetSkeleton = EditorGlobals.getActiveSkeleton(target);
                    if (targetSkeleton == null) {
                        return false;
                    }
                    if (targetSkeleton.skin == null) {
                        if (dragPayload != null) {
                            dragPayload.setInvalidDragActor(this.helper.noSkinTooltip);
                        }
                        return false;
                    }
                    if (draggedAttachment.isSkinPlaceholder()) {
                        return false;
                    }
                    if (draggedNodes.size > 1) {
                        return false;
                    }
                    if (draggedAttachment.skinPlaceholder == target) {
                        return false;
                    }
                    if (draggedAttachment instanceof MeshAttachmentModel) {
                        MeshAttachmentModel draggedMesh = (MeshAttachmentModel)draggedAttachment;
                        if (draggedMesh.isLinkedMesh() && draggedMesh.parentMesh == placeholder.getSkinAttachment()) {
                            return false;
                        }
                    }
                } else if (target instanceof AttachmentModel) {
                    AttachmentModel attachment = (AttachmentModel)target;
                    if (draggedAttachment.isSkinPlaceholder()) {
                        return false;
                    }
                    if (attachment.hasSkinPlaceholder()) {
                        if (draggedNodes.size != 1) {
                            return false;
                        }
                        if (attachment.skin != attachment.getActiveSkeleton().skin) {
                            return false;
                        }
                    }
                    if (draggedAttachment instanceof MeshAttachmentModel && attachment.hasSkinPlaceholder() && ((MeshAttachmentModel)draggedAttachment).parentMesh == target) {
                        return false;
                    }
                } else {
                    if (target instanceof SkinModel) {
                        if (draggedNodes.size != 1) {
                            return false;
                        }
                        if (!draggedAttachment.hasSkinPlaceholder()) {
                            return false;
                        }
                        if (draggedAttachment.getActiveSkeleton() != EditorGlobals.getActiveSkeleton(target)) {
                            return false;
                        }
                        ItemTreeNode parent = (ItemTreeNode)this.helper.targetNode.getParent();
                        return parent.getValue() instanceof SkinPlaceholderModel;
                    }
                    return false;
                }
            }
            return true;
        }
        if (dragged instanceof TreeFolderModel) {
            boolean isSameParent = this.allHaveParent(draggedNodes, (ItemTreeNode)draggedNode.getParent());
            Array<TreeFolderModel> draggedFolders = new Array<>(draggedNodes.size);
            for (ItemTreeNode node : draggedNodes) {
                draggedFolders.add((TreeFolderModel)node.getValue());
            }
            return canDropFolder((TreeFolderModel)dragged, target, draggedFolders, isSameParent);
        }
        if (dragged instanceof HierarchyModel) {
            boolean isSameFolderParent = this.allHaveParent(draggedNodes, (ItemTreeNode)draggedNode.getParent());
            Array<HierarchyModel> draggedItems = new Array<>(draggedNodes.size);
            for (ItemTreeNode node : draggedNodes) {
                draggedItems.add((HierarchyModel)node.getValue());
            }
            return canDropHierarchyItem((HierarchyModel)dragged, target, draggedItems, isSameFolderParent);
        }
        return false;
    }

    private boolean allHaveParent(Array<ItemTreeNode> nodes, ItemTreeNode parent) {
        for (ItemTreeNode node : nodes) {
            if (node.getParent() == parent) continue;
            return false;
        }
        return true;
    }

    private boolean checkReorder(Actor targetActor, ItemTreeNode draggedNode, Object dragged, Object target, Array<ItemTreeNode> draggedNodes, SkeletonModel skeleton, Class<?> type, Array order, Array originalOrder, boolean insertAsFirstChild, boolean isReversed) {
        boolean valid = true;
        int offset = isReversed ? 0 : 1;
        if (insertAsFirstChild) {
            if (!this.helper.targetNode.hasChildren()) {
                return false;
            }
            target = ((ItemTreeNode)this.helper.targetNode.getChildren().first()).getValue();
            offset = isReversed ? 1 : 0;
        } else if (this.helper.targetNode.getParent() != null) {
            Array<ItemTreeNode> siblings = ((ItemTreeNode)this.helper.targetNode.getParent()).getChildren();
            int idx = siblings.indexOf(this.helper.targetNode, true);
            if (idx < siblings.size - 1 && siblings.get(idx + 1) == draggedNode) {
                valid = false;
            }
        }
        int selCount = draggedNodes.size;
        for (int i = 0; i < selCount; ++i) {
            if (draggedNodes.get(i).getValue() == target) {
                valid = false;
                break;
            }
        }
        if (target == dragged) {
            valid = false;
        } else if (!type.isInstance(target)) {
            valid = false;
        } else {
            SkeletonModel targetSkel;
            if (type == DrawOrderEntryModel.class) {
                SlotModel slot = ((DrawOrderEntryModel)target).slotModel;
                target = slot;
                targetSkel = slot.skeleton;
                dragged = ((DrawOrderEntryModel)dragged).slotModel;
            } else {
                targetSkel = ((ConstraintModel)target).skeleton;
            }
            if (targetSkel != skeleton) {
                valid = false;
            }
        }
        if (!valid) {
            if (originalOrder != null) {
                order.clear();
                order.addAll(originalOrder);
            }
            return false;
        }
        this.helper.dropIndicator.setVisible(true);
        float scrollPad = this.treePanel.treeScrollPane.isScrollX() ? 5.0f : 0.0f;
        this.helper.dropIndicator.setBounds(5.0f, targetActor.getY() - 3.0f + scrollPad, this.helper.selectionHistory.getWidth() - 10.0f, 2.0f);
        Array<Object> draggedValues = new Array<>(draggedNodes.size);
        for (int i = 0; i < draggedNodes.size; ++i) {
            Object item = draggedNodes.get(i).getValue();
            if (item instanceof DrawOrderEntryModel) {
                item = ((DrawOrderEntryModel)item).slotModel;
            }
            draggedValues.add(item);
        }
        UndoManager.record(order);
        applyReorderInsertion(order, dragged, target, offset, draggedValues);
        return true;
    }
}
