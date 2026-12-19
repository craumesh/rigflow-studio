package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.TintedIconDrawable;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.properties.constraint.ConstraintTypeFilterButton;
import com.ownProject.rigflow.editor.properties.constraint.PathConstraintIconDrawable;
import com.ownProject.rigflow.editor.properties.event.EventAudioIconDrawable;
import com.ownProject.rigflow.editor.properties.slot.SlotIconState;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.viewport.AttachmentSkinWarningDrawable;
import com.ownProject.rigflow.editor.viewport.BoneIconDrawable;
import com.ownProject.rigflow.editor.viewport.SlotIconDrawable;
import java.util.Comparator;

/**
 * Builds and updates skeleton tree node hierarchies, ordering comparators, and draw-order slot node badges.
 */
final class TreeNodeBuilder {
    static final Comparator<ItemTreeNode> treeOrderComparator = new Comparator<ItemTreeNode>() {
        private int getTypeOrder(Object item) {
            if (item instanceof AttachmentModel) {
                return 0;
            }
            Class<?> classValue = item.getClass();
            if (classValue == SlotModel.class) {
                return 1;
            }
            if (classValue == BoneModel.class) {
                return 2;
            }
            return 3;
        }

        @Override
        public int compare(ItemTreeNode first, ItemTreeNode second) {
            Object value = first.getValue();
            NamedItem secondItem = (NamedItem)second.getValue();
            int orderDiff = this.getTypeOrder(value) - this.getTypeOrder(secondItem);
            return orderDiff != 0 ? orderDiff : (value instanceof NamedItem ? ModelComparator.naturalNameComparator.compare((NamedItem)value, secondItem) : 0);
        }
    };

    /**
     * Orders draw order slot nodes (whose values are {@link DrawOrderEntryModel}s) by descending
     * {@link DrawOrderEntryModel#drawOrderIndex}, so the slot drawn last is listed first.
     */
    static final Comparator<ItemTreeNode> nodeOrderComparator = new Comparator<ItemTreeNode>() {
        @Override
        public int compare(ItemTreeNode first, ItemTreeNode second) {
            return this.drawOrderIndex(second) - this.drawOrderIndex(first);
        }

        private int drawOrderIndex(ItemTreeNode node) {
            return ((DrawOrderEntryModel)node.getValue()).drawOrderIndex;
        }
    };

    private final TreePanel panel;
    private final TreeSlotDrawOrderCache slotDrawOrderCache = new TreeSlotDrawOrderCache();
    private final Array<ItemTreeNode> savedRootNodes = new Array<>();
    private final Array<ItemTreeNode> savedSelection = new Array<>();

    TreeNodeBuilder(TreePanel panel) {
        this.panel = panel;
    }

    void rebuildAllTrees(boolean updateAllAttachments) {
        Array<ItemTreeNode> rootNodes = this.panel.selectionHistory.getRootNodes();
        for (int i = rootNodes.size - 1; i >= 0; --i) {
            ItemTreeNode currentItem = rootNodes.get(i);
            SkeletonModel existingSkeleton = (SkeletonModel)currentItem.getValue();
            if (EditorGlobals.editor.project.skeletons.contains(existingSkeleton, false)) continue;
            currentItem.remove();
        }
        this.savedRootNodes.addAll(this.panel.selectionHistory.getRootNodes());
        this.savedSelection.addAll(this.panel.uiSelection.toArray());
        this.panel.selectionHistory.clearChildren();
        this.panel.setRebuilding(true);
        try {
            for (int i = EditorGlobals.editor.project.skeletons.size - 1; i >= 0; --i) {
                SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(i);
                ItemTreeNode itemTreeNode = null;
                for (ItemTreeNode savedNode : this.savedRootNodes) {
                    if (savedNode.getValue() == skeletonModel) {
                        itemTreeNode = savedNode;
                        break;
                    }
                }
                if (itemTreeNode != null) {
                    this.panel.selectionHistory.add(itemTreeNode);
                }
                this.rebuildSkeletonTree(skeletonModel, false, updateAllAttachments);
            }
        } finally {
            this.panel.setRebuilding(false);
        }
        try {
            this.panel.uiSelection.clear();
            for (ItemTreeNode selectedNode : this.savedSelection) {
                ItemTreeNode itemTreeNode = this.panel.selectionHistory.findMatchingNode(selectedNode);
                if (itemTreeNode == null) continue;
                this.panel.uiSelection.add(itemTreeNode);
            }
            if (this.panel.selectionHistory.getOverNode() != null) {
                this.panel.selectionHistory.setOverNode(this.panel.selectionHistory.findMatchingNode((ItemTreeNode)this.panel.selectionHistory.getOverNode()));
            }
        } catch (Throwable e) {
            EditorGlobals.logWarning("Unable to restore selection:", e);
        }
        this.savedRootNodes.clear();
        this.savedSelection.clear();
        this.panel.updateSearchFilter();
    }

    void rebuildSkeletonTree(SkeletonModel skeleton, boolean restoreSelection, boolean updateAllAttachments) {
        Array<String> treeFilters = EditorGlobals.prefs.treeFilters;
        boolean showBones = true;
        boolean showSlots = true;
        boolean showRegions = true;
        boolean showMeshes = true;
        boolean showBounds = true;
        boolean showClipping = true;
        boolean showPaths = true;
        boolean showPoints = true;
        boolean showPlaceholders = true;
        if (treeFilters.notEmpty() && EditorGlobals.prefs.treeFilter) {
            showBones = treeFilters.contains("bones", false);
            showSlots = treeFilters.contains("slots", false);
            showRegions = treeFilters.contains("regions", false);
            showMeshes = treeFilters.contains("meshes", false);
            showBounds = treeFilters.contains("bounds", false);
            showClipping = treeFilters.contains("clipping", false);
            showPaths = treeFilters.contains("paths", false);
            showPoints = treeFilters.contains("points", false);
            showPlaceholders = treeFilters.contains("placeholders", false);
        }
        boolean isSkeletonVisible = skeleton.visible;
        if (isSkeletonVisible) {
            skeleton.updateRuntimeSkeleton(updateAllAttachments, true);
        }
        ItemTreeNode existingRootNode = this.panel.selectionHistory.findNode(skeleton);
        int rootIndex = -1;
        if (existingRootNode != null) {
            existingRootNode.unlinkModels();
            rootIndex = this.panel.selectionHistory.getRootNodes().indexOf(existingRootNode, true);
            if (rootIndex == -1) {
                existingRootNode = null;
            }
        }
        ItemTreeNode skeletonNode = new ItemTreeNode(this.panel, "icon-skeleton", skeleton, skeleton.visible, false, skeleton.name);
        Drawable skeletonIcon = EditorGlobals.skin.getDrawable("icon-skeleton");
        skeletonNode.setIcon(skeletonIcon);
        boolean wasFirstChildExpanded = false;
        if (existingRootNode != null) {
            if (existingRootNode.hasChildren()) {
                ItemTreeNode oldFirstChildNode = (ItemTreeNode)existingRootNode.getChildren().first();
                wasFirstChildExpanded = oldFirstChildNode.isExpanded();
            }
            this.panel.selectionHistory.insert(rootIndex, skeletonNode);
            existingRootNode.remove();
        } else {
            this.panel.selectionHistory.add(skeletonNode);
        }
        ((ItemTreeNodeLabel)skeletonNode.getActor()).setText(skeleton.name);
        if (isSkeletonVisible) {
            ItemTreeNode rootBoneNode = null;
            if (showBones) {
                for (BoneModel bone : skeleton.bones) {
                    if (!bone.visibleInTree) continue;
                    ItemTreeNode boneNode = new ItemTreeNode(this.panel, SkinMembershipService.createBoneSkinWarningDrawable(bone, new BoneIconDrawable(bone)), bone, bone.visible, true, bone.name);
                    ItemTreeNode parentBoneNode;
                    if (bone.parent == null) {
                        rootBoneNode = boneNode;
                        parentBoneNode = skeletonNode;
                    } else {
                        parentBoneNode = rootBoneNode.findNode(bone.parent);
                    }
                    if (parentBoneNode == null) {
                        StringBuilder errorDetails = new StringBuilder();
                        int boneCount = skeleton.bones.size;
                        for (int i = 0; i < boneCount; ++i) {
                            BoneModel debugBone = skeleton.bones.get(i);
                            errorDetails.append(EditorGlobals.describeBone(debugBone) + " " + (debugBone != null ? Integer.valueOf(debugBone.hashCode()) : "") + ": " + EditorGlobals.describeBone(debugBone.parent) + " " + (debugBone.parent != null ? debugBone.parent.hashCode() + " " + debugBone.parent.skeleton.hashCode() : "") + ", " + (debugBone.parent != null ? EditorGlobals.describeBone(debugBone.parent.parent) : "null") + " " + (debugBone.parent != null && debugBone.parent.parent != null ? debugBone.parent.parent.hashCode() + " " + debugBone.parent.parent.skeleton.hashCode() : "") + " " + (debugBone == debugBone.parent ? " SAME" : "") + "\n");
                        }
                        throw new RuntimeException("Unable to find parent bone node for: " + EditorGlobals.describeBone(bone) + "\n" + errorDetails.toString().trim());
                    }
                    parentBoneNode.add(boneNode);
                    if (bone.skins.notEmpty()) {
                        boneNode.addFilterButton(new ConstraintTypeFilterButton(bone.skins));
                    }
                    int constraintCount = bone.targetingIkConstraints.size;
                    for (int i = 0; i < constraintCount; ++i) {
                        boneNode.addFilterButton(new ConstraintTypeFilterButton(bone.targetingIkConstraints.get(i), true));
                    }
                    constraintCount = bone.constrainingIkConstraints.size;
                    for (int i = 0; i < constraintCount; ++i) {
                        boneNode.addFilterButton(new ConstraintTypeFilterButton(bone.constrainingIkConstraints.get(i), false));
                    }
                    constraintCount = bone.targetingTransformConstraints.size;
                    for (int i = 0; i < constraintCount; ++i) {
                        boneNode.addFilterButton(new ConstraintTypeFilterButton(bone.targetingTransformConstraints.get(i), true));
                    }
                    constraintCount = bone.constrainingTransformConstraints.size;
                    for (int i = 0; i < constraintCount; ++i) {
                        boneNode.addFilterButton(new ConstraintTypeFilterButton(bone.constrainingTransformConstraints.get(i), false));
                    }
                    constraintCount = bone.constrainingPathConstraints.size;
                    for (int i = 0; i < constraintCount; ++i) {
                        boneNode.addFilterButton(new ConstraintTypeFilterButton(bone.constrainingPathConstraints.get(i), false));
                    }
                }
            }
            TreeSlotDrawOrderCache drawOrderCache = this.computeSlotDrawOrderCache(skeleton);
            Object[] drawOrderItems = skeleton.getActiveDrawOrder().items;
            int drawOrderCount = skeleton.getActiveDrawOrder().size;
            if (showSlots) {
                ItemTreeNode slotsRootNode = null;
                if (!showBones) {
                    slotsRootNode = new ItemTreeNode(this.panel, "icon-slotRoot", skeleton.slotsNode, null, true, EditorGlobals.localize("Slots"));
                    slotsRootNode.hasReorderableChildren = true;
                    skeletonNode.add(slotsRootNode);
                }
                for (int drawOrderIndex = drawOrderCount - 1; drawOrderIndex >= 0; --drawOrderIndex) {
                    SlotModel slotModel = (SlotModel)drawOrderItems[drawOrderIndex];
                    if (showBones && !slotModel.bone.visibleInTree) continue;
                    ItemTreeNode slotNode = new ItemTreeNode(this.panel, new SlotIconDrawable(slotModel), showBones ? slotModel : slotModel.drawOrderPart, slotModel.visible, true, slotModel.name);
                    if (showBones) {
                        ItemTreeNode boneParentNode = rootBoneNode.findNode(slotModel.bone);
                        if (boneParentNode == null) {
                            throw new RuntimeException("Unable to find slot's bone node: " + EditorGlobals.describeBone(slotModel.bone));
                        }
                        boneParentNode.add(slotNode);
                    } else {
                        ((SlotIconDrawable)slotNode.getIcon()).iconState = computeSlotDrawOrderIconState(slotModel, drawOrderCache, EditorGlobals.editor.animateMode);
                        slotsRootNode.add(slotNode);
                    }
                    int pathConstraintCount = skeleton.pathConstraints.size;
                    for (int i = 0; i < pathConstraintCount; ++i) {
                        PathConstraintModel pathConstraint = skeleton.pathConstraints.get(i);
                        if (pathConstraint.targetSlot != slotModel) continue;
                        slotNode.addFilterButton(new ConstraintTypeFilterButton(pathConstraint, true));
                    }
                }
            }
            Object[] attachmentItems = skeleton.attachments.items;
            if (showRegions || showMeshes || showBounds || showClipping || showPaths || showPoints || showPlaceholders) {
                ItemTreeNode attachmentsRootNode = null;
                if (!showSlots && !showBones) {
                    attachmentsRootNode = new ItemTreeNode(this.panel, "icon-attachment", skeleton.attachmentsNode, null, true, EditorGlobals.localize("Attachments"));
                    skeletonNode.add(attachmentsRootNode);
                }
                int attachmentCount = skeleton.attachments.size;
                for (int j = 0; j < attachmentCount; ++j) {
                    AttachmentModel attachment = (AttachmentModel)attachmentItems[j];
                    if (attachment.hasSkinPlaceholder() || (showSlots || showBones) && !attachment.slot.bone.visibleInTree || (attachment instanceof RegionAttachmentModel ? !showRegions : (attachment instanceof MeshAttachmentModel ? !showMeshes : (attachment instanceof BoundingBoxAttachmentModel ? !showBounds : (attachment instanceof ClippingAttachmentModel ? !showClipping : (attachment instanceof PathAttachmentModel ? !showPaths : (attachment instanceof PointAttachmentModel ? !showPoints : attachment.isSkinPlaceholder() && !showPlaceholders))))))) continue;
                    ItemTreeNode attachmentNode = this.createAttachmentNode(attachment, true);
                    ItemTreeNode attachmentParentNode;
                    if (showSlots) {
                        attachmentParentNode = skeletonNode.findNode(showBones ? attachment.slot : attachment.slot.drawOrderPart);
                        if (attachmentParentNode == null) {
                            if (showBones) {
                                throw new RuntimeException("Unable to find attachment's slot node: " + EditorGlobals.describeSlot(attachment.slot));
                            }
                            throw new RuntimeException("Unable to find attachment's drawing slot node: " + EditorGlobals.describeSlot(attachment.slot));
                        }
                    } else if (showBones) {
                        attachmentParentNode = rootBoneNode.findNode(attachment.slot.bone);
                        if (attachmentParentNode == null) {
                            throw new RuntimeException("Unable to find attachment's bone node: " + EditorGlobals.describeBone(attachment.slot.bone));
                        }
                    } else {
                        attachmentParentNode = attachmentsRootNode;
                    }
                    attachmentParentNode.add(attachmentNode);
                }
            }
            ItemTreeNode sectionNode = new ItemTreeNode(this.panel, "icon-constraints", skeleton.constraintsNode, null, false, EditorGlobals.localize("Constraints"));
            sectionNode.hasReorderableChildren = true;
            boolean hideSkinConstraints = EditorGlobals.prefs.treeHideSkinBones;
            for (ConstraintModel constraintModel : skeleton.constraints) {
                if (hideSkinConstraints && constraintModel.skins.notEmpty() && !constraintModel.active) continue;
                if (constraintModel instanceof IkConstraintModel) {
                    sectionNode.add(this.createIkConstraintNode((IkConstraintModel)constraintModel, true, true));
                    continue;
                }
                if (constraintModel instanceof TransformConstraintModel) {
                    sectionNode.add(this.createTransformConstraintNode((TransformConstraintModel)constraintModel, true, true));
                    continue;
                }
                if (constraintModel instanceof PathConstraintModel) {
                    sectionNode.add(this.createPathConstraintNode((PathConstraintModel)constraintModel, true, true));
                    continue;
                }
                throw new RuntimeException(constraintModel.getClass().getName());
            }
            skeletonNode.add(sectionNode);
            if (showSlots && showBones) {
                sectionNode = new ItemTreeNode(this.panel, "icon-drawOrderRoot", skeleton.drawOrderNode, null, true, EditorGlobals.localize("Draw Order#startcaps"));
                sectionNode.hasReorderableChildren = true;
                for (int drawOrderIndex = 0; drawOrderIndex < drawOrderCount; ++drawOrderIndex) {
                    SlotModel drawOrderSlot = (SlotModel)drawOrderItems[drawOrderIndex];
                    ItemTreeNode drawOrderSlotNode = new ItemTreeNode(this.panel, new SlotIconDrawable(drawOrderSlot), drawOrderSlot.drawOrderPart, drawOrderSlot.visible, false, drawOrderSlot.name);
                    ((SlotIconDrawable)drawOrderSlotNode.getIcon()).iconState = computeSlotDrawOrderIconState(drawOrderSlot, drawOrderCache, EditorGlobals.editor.animateMode);
                    sectionNode.insert(0, drawOrderSlotNode);
                }
                skeletonNode.add(sectionNode);
            }
            sectionNode = new ItemTreeNode(this.panel, "icon-skinsRoot", skeleton.skinsNode, null, false, EditorGlobals.localize("Skins"));
            this.populateSkinFolder(sectionNode, skeleton.skinsRoot, showBones);
            skeletonNode.add(sectionNode);
            ItemTreeNode eventsNode = new ItemTreeNode(this.panel, "icon-eventRoot", skeleton.eventsNode, null, false, EditorGlobals.localize("Events"));
            this.populateEventFolder(eventsNode, skeleton.eventsRoot);
            skeletonNode.add(eventsNode);
            ItemTreeNode animationsRootNode = new ItemTreeNode(this.panel, "icon-animationRoot", skeleton.animationsNode, null, false, EditorGlobals.localize("Animations"));
            this.populateAnimationFolder(animationsRootNode, skeleton.animationsRoot);
            skeletonNode.add(animationsRootNode);
            if (!EditorGlobals.editor.animateMode) {
                skeletonNode.add(skeleton.imagesNode);
                skeletonNode.add(skeleton.audioNode);
            }
            Array<Node<?, ?, ?>> rootNodes = this.panel.selectionHistory.getRootNodes();
            for (Node<?, ?, ?> rootNode : rootNodes) {
                if (!rootNode.hasChildren()) continue;
                ItemTreeNode rootFirstChildNode = (ItemTreeNode)rootNode.getChildren().first();
                sortChildrenRecursive(rootFirstChildNode);
            }
        }
        skeletonNode.beginFilter(false);
        if (wasFirstChildExpanded && skeletonNode.hasChildren()) {
            ((ItemTreeNode)skeletonNode.getChildren().first()).setExpanded(wasFirstChildExpanded);
        }
        if (restoreSelection) {
            try {
                Array<ItemTreeNode> previousSelection = new Array<>(this.panel.uiSelection.toArray());
                this.panel.uiSelection.clear();
                for (ItemTreeNode prevSelectedNode : previousSelection) {
                    ItemTreeNode matchedNode = this.panel.selectionHistory.findMatchingNode(prevSelectedNode);
                    if (matchedNode != null) {
                        this.panel.uiSelection.add(matchedNode);
                        continue;
                    }
                    if (!(prevSelectedNode.getValue() instanceof AttachmentModel)) continue;
                    AttachmentModel selectedAttachment = (AttachmentModel)prevSelectedNode.getValue();
                    if (!selectedAttachment.hasSkinPlaceholder()) continue;
                    ItemTreeNode placeholderNode = this.panel.selectionHistory.findNode(selectedAttachment.skinPlaceholder);
                    if (placeholderNode == null || !placeholderNode.hasChildren()) continue;
                    this.panel.uiSelection.add((ItemTreeNode)placeholderNode.getChildren().first());
                }
                if (this.panel.selectionHistory.getOverNode() != null) {
                    this.panel.selectionHistory.setOverNode(this.panel.selectionHistory.findMatchingNode((ItemTreeNode)this.panel.selectionHistory.getOverNode()));
                }
            } catch (Throwable e) {
                EditorGlobals.logWarning("Unable to restore selection:", e);
            }
        }
        AnimationKeyStateManager.refreshKeyStatesRecursive(skeletonNode);
        skeleton.imagesNode.clearItemFlags(skeleton.imagesNode);
        skeleton.audioNode.clearItemFlags(skeleton.audioNode);
        this.panel.updateSearchFilter();
    }

    private ItemTreeNode createAttachmentNode(AttachmentModel attachment, boolean showVisibility) {
        Drawable baseIcon = EditorGlobals.getAttachmentIcon(attachment, true);
        Drawable icon = attachment instanceof VertexAttachmentModel ? new AttachmentSkinWarningDrawable(baseIcon, attachment) : baseIcon;
        boolean keyable = attachment instanceof VertexAttachmentModel && attachment.slot.isResolvedAttachmentActive();
        ItemTreeNode attachmentNode = new ItemTreeNode(this.panel, icon, attachment, showVisibility ? Boolean.valueOf(attachment.isCurrentAttachment()) : null, keyable, attachment.name);
        if (attachment.isSkinPlaceholder()) {
            SkeletonModel activeSkeleton = attachment.getActiveSkeleton();
            if (EditorGlobals.prefs.treeShowAllSkins) {
                for (SkinModel skin : activeSkeleton.skins) {
                    boolean hasSkinAttachment = false;
                    for (AttachmentModel skinAttachment : skin.attachments) {
                        if (skinAttachment.skinPlaceholder != attachment) continue;
                        ItemTreeNode skinNode = this.createSkinNode(skin, false, false);
                        skinNode.add(this.createAttachmentNode(skinAttachment, false));
                        attachmentNode.add(skinNode);
                        hasSkinAttachment = true;
                        break;
                    }
                    if (hasSkinAttachment || skin != activeSkeleton.skin) continue;
                    attachmentNode.add(this.createSkinNode(skin, false, false));
                }
                return attachmentNode;
            }
            if (activeSkeleton.skin == null) return attachmentNode;
            for (AttachmentModel activeSkinAttachment : activeSkeleton.skin.attachments) {
                if (activeSkinAttachment.skinPlaceholder != attachment) continue;
                attachmentNode.add(this.createAttachmentNode(activeSkinAttachment, false));
                return attachmentNode;
            }
            return attachmentNode;
        }
        if (attachment instanceof PathAttachmentModel && attachment.isCurrentAttachment()) {
            Array<PathConstraintModel> pathConstraints = attachment.getActiveSkeleton().pathConstraints;
            int constraintCount = pathConstraints.size;
            for (int i = 0; i < constraintCount; ++i) {
                PathConstraintModel pathConstraint = pathConstraints.get(i);
                if (pathConstraint.targetSlot != attachment.slot) continue;
                attachmentNode.addFilterButton(new ConstraintTypeFilterButton(pathConstraint, true));
            }
        }
        return attachmentNode;
    }

    private ItemTreeNode createSkinNode(SkinModel skinModel, boolean includeBones, boolean includeConstraints) {
        ItemTreeNode skinNode = new ItemTreeNode(this.panel, "icon-skin", skinModel, skinModel == skinModel.skeleton.skin, false, skinModel.name);
        if (includeBones) {
            for (BoneModel boneModel : skinModel.bones) {
                ItemTreeNode existingNode = boneModel.getItemTreeNode(true);
                skinNode.add(new ItemTreeNode(this.panel, new BoneIconDrawable(boneModel), boneModel, null, false, boneModel.name));
                boneModel.setItemTreeNode(existingNode);
            }
        }
        if (includeConstraints) {
            for (ConstraintModel constraint : skinModel.constraints) {
                if (!(constraint instanceof IkConstraintModel)) continue;
                IkConstraintModel ikConstraint = (IkConstraintModel)constraint;
                ItemTreeNode existingNode = ikConstraint.getItemTreeNode(false);
                skinNode.add(this.createIkConstraintNode(ikConstraint, false, false));
                ikConstraint.setItemTreeNode(existingNode);
            }
            for (ConstraintModel constraint : skinModel.constraints) {
                if (!(constraint instanceof TransformConstraintModel)) continue;
                TransformConstraintModel transformConstraint = (TransformConstraintModel)constraint;
                ItemTreeNode existingNode = transformConstraint.getItemTreeNode(false);
                skinNode.add(this.createTransformConstraintNode(transformConstraint, false, false));
                transformConstraint.setItemTreeNode(existingNode);
            }
            for (ConstraintModel constraint : skinModel.constraints) {
                if (!(constraint instanceof PathConstraintModel)) continue;
                PathConstraintModel pathConstraint = (PathConstraintModel)constraint;
                ItemTreeNode existingNode = pathConstraint.getItemTreeNode(false);
                skinNode.add(this.createPathConstraintNode(pathConstraint, false, false));
                pathConstraint.setItemTreeNode(existingNode);
            }
        }
        return skinNode;
    }

    private ItemTreeNode createIkConstraintNode(IkConstraintModel ikConstraint, boolean showKeyButton, boolean showSkinFilter) {
        ItemTreeNode node = new ItemTreeNode(this.panel, SkinMembershipService.createConstraintSkinWarningDrawable(ikConstraint, new TintedIconDrawable("icon-constraintIK", ikConstraint.targetBone.color)), ikConstraint, null, ikConstraint.active && showKeyButton, ikConstraint.name);
        if (showSkinFilter && ikConstraint.skins.notEmpty()) {
            node.addFilterButton(new ConstraintTypeFilterButton(ikConstraint.skins));
        }
        return node;
    }

    private ItemTreeNode createTransformConstraintNode(TransformConstraintModel transformConstraint, boolean showKeyButton, boolean showSkinFilter) {
        ItemTreeNode node = new ItemTreeNode(this.panel, SkinMembershipService.createConstraintSkinWarningDrawable(transformConstraint, new TintedIconDrawable("icon-constraintTransform", transformConstraint.targetBone.color)), transformConstraint, null, transformConstraint.active && showKeyButton, transformConstraint.name);
        if (showSkinFilter && transformConstraint.skins.notEmpty()) {
            node.addFilterButton(new ConstraintTypeFilterButton(transformConstraint.skins));
        }
        return node;
    }

    private ItemTreeNode createPathConstraintNode(PathConstraintModel pathConstraint, boolean showKeyButton, boolean showSkinFilter) {
        ItemTreeNode node = new ItemTreeNode(this.panel, SkinMembershipService.createConstraintSkinWarningDrawable(pathConstraint, new PathConstraintIconDrawable(pathConstraint, false)), pathConstraint, null, pathConstraint.active && showKeyButton, pathConstraint.name);
        if (showSkinFilter && pathConstraint.skins.notEmpty()) {
            node.addFilterButton(new ConstraintTypeFilterButton(pathConstraint.skins));
        }
        return node;
    }

    private void populateAnimationFolder(ItemTreeNode parentNode, TreeFolderModel folder) {
        for (TreeFolderModel subFolder : folder.subfolders) {
            ItemTreeNode folderNode = new ItemTreeNode(this.panel, "icon-folder", subFolder, null, false, subFolder.name);
            parentNode.add(folderNode);
            this.populateAnimationFolder(folderNode, subFolder);
        }
        for (Object item : folder.items) {
            AnimationModel animation = (AnimationModel)item;
            parentNode.add(new ItemTreeNode(this.panel, "icon-animation", animation, animation.selected, false, animation.name));
        }
    }

    private void populateSkinFolder(ItemTreeNode parentNode, TreeFolderModel folder, boolean includeBones) {
        for (TreeFolderModel subFolder : folder.subfolders) {
            ItemTreeNode folderNode = new ItemTreeNode(this.panel, "icon-folder", subFolder, null, false, subFolder.name);
            parentNode.add(folderNode);
            this.populateSkinFolder(folderNode, subFolder, includeBones);
        }
        for (Object skin : folder.items) {
            parentNode.add(this.createSkinNode((SkinModel)skin, includeBones, true));
        }
    }

    private void populateEventFolder(ItemTreeNode parentNode, TreeFolderModel folder) {
        for (TreeFolderModel subFolder : folder.subfolders) {
            ItemTreeNode folderNode = new ItemTreeNode(this.panel, "icon-folder", subFolder, null, false, subFolder.name);
            parentNode.add(folderNode);
            this.populateEventFolder(folderNode, subFolder);
        }
        for (Object item : folder.items) {
            EventModel event = (EventModel)item;
            Drawable icon = !event.hasAudioPath() ? EditorGlobals.skin.getDrawable("icon-event") : new EventAudioIconDrawable("icon-event-audio", event);
            parentNode.add(new ItemTreeNode(this.panel, icon, event, event.exportEnabled, event.skeleton.visible, event.name));
        }
    }

    void updateDrawOrderNodes(SkeletonModel skeleton) {
        ItemTreeNode drawOrderNode = this.panel.selectionHistory.findNode(skeleton);
        if (drawOrderNode == null) {
            return;
        }
        boolean showBones = true;
        if (EditorGlobals.prefs.treeFilters.notEmpty() && EditorGlobals.prefs.treeFilter) {
            showBones = EditorGlobals.prefs.treeFilters.contains("bones", false);
        }
        drawOrderNode = drawOrderNode.findNode(showBones ? skeleton.drawOrderNode : skeleton.slotsNode);
        if (drawOrderNode == null) {
            return;
        }
        TreeSlotDrawOrderCache drawOrderCache = this.computeSlotDrawOrderCache(skeleton);
        Array<SlotModel> activeDrawOrder = skeleton.getActiveDrawOrder();
        int slotCount = activeDrawOrder.size;
        for (int index = 0; index < slotCount; ++index) {
            SlotModel slot = activeDrawOrder.get(index);
            slot.drawOrderPart.drawOrderIndex = index;
            ItemTreeNode slotNode = slot.drawOrderPart.getItemTreeNode(true);
            if (slotNode == null) continue;
            ((SlotIconDrawable)slotNode.getIcon()).iconState = computeSlotDrawOrderIconState(slot, drawOrderCache, EditorGlobals.editor.animateMode);
        }
        int oldOrderHash = drawOrderNode.getChildren().hashCode();
        drawOrderNode.getChildren().sort(nodeOrderComparator);
        if (drawOrderNode.getChildren().hashCode() != oldOrderHash) {
            drawOrderNode.updateChildren();
        }
    }

    private TreeSlotDrawOrderCache computeSlotDrawOrderCache(SkeletonModel skeleton) {
        if (!EditorGlobals.editor.animateMode) {
            return null;
        }
        this.slotDrawOrderCache.baselineSlots = skeleton.slots;
        AnimationModel animation = skeleton.getSelectedAnimation(true);
        if (animation != null && EditorGlobals.editor.animateMode) {
            AnimationKey animationKey = null;
            if (EditorGlobals.ui.dopesheet.dopesheet.dopesheetFilterPanel.isTimelineShown(DrawOrderTimeline.class)) {
                TimelineGroupModel drawOrderGroup = animation.getDrawOrderTimelineGroup();
                if (drawOrderGroup != null) {
                    float currentFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
                    TimelineModel timelineModel = drawOrderGroup.timelines.first();
                    Object[] keyItems = timelineModel.keys.items;
                    int keyCount = timelineModel.keys.size;
                    for (int j = 0; j < keyCount; ++j) {
                        AnimationKey key = (AnimationKey)keyItems[j];
                        if (key.time >= currentFrame) break;
                        animationKey = key;
                    }
                }
            }
            if (animationKey != null) {
                this.slotDrawOrderCache.baselineSlots = SkeletonSlotLookup.applyOffsets(animationKey.drawOrderOffsets, skeleton.slots);
            }
        }
        SkeletonSlotLookup.computeOffsets(this.slotDrawOrderCache.baselineSlots, skeleton.drawOrder, this.slotDrawOrderCache.slotOffsets);
        return this.slotDrawOrderCache;
    }

    static int computeSlotDrawOrderIconState(SlotModel slot, TreeSlotDrawOrderCache drawOrderCache, boolean animateMode) {
        int iconState = SlotIconState.NORMAL;
        if (animateMode && drawOrderCache != null) {
            int offset = 0;
            int count = drawOrderCache.slotOffsets.size;
            for (int j = 0; j < count; ++j) {
                SkeletonSlotLookup slotOffset = drawOrderCache.slotOffsets.get(j);
                if (slotOffset.slotModel == slot) {
                    offset = slotOffset.intValue;
                    break;
                }
            }
            if (offset < 0) {
                iconState = SlotIconState.ORDER_DOWN;
            } else if (offset > 0) {
                iconState = SlotIconState.ORDER_UP;
            }
        }
        return iconState;
    }

    /**
     * Sorts the children of {@code parent} and of every node below it by type and name. Children the user orders
     * themselves (such as the slots-only list, which is in draw order) keep their order; their own children are
     * still sorted.
     */
    static void sortChildrenRecursive(ItemTreeNode parent) {
        Array<ItemTreeNode> nodes = parent.getChildren();
        if (!parent.hasReorderableChildren) {
            EditorGlobals.sort.sort(nodes, treeOrderComparator);
        }
        int count = nodes.size;
        for (int j = 0; j < count; ++j) {
            sortChildrenRecursive(nodes.get(j));
        }
    }
}
