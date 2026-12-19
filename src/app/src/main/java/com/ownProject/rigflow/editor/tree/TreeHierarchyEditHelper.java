package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.KeyedObjectSet;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.viewport.ViewportDropTarget;
import java.util.Comparator;

public final class TreeHierarchyEditHelper {
    private TreePanel treePanel;
    public SelectionHistory selectionHistory;
    ImageWidget dropIndicator;
    ItemTreeNode targetNode;
    ItemTreeNode topTargetNode;
    boolean isReorderDrag;
    Array<SlotModel> originalDrawOrder;
    Array<ConstraintModel> originalConstraints;
    Container setupModeOnlyTooltip;
    Container noSkinTooltip;
    private KeyedObjectSet<BoneModel, SkinModel> bonesAddedToSkins = new KeyedObjectSet<>();
    UnstableOrderedSet<SkeletonModel> skeletonsToRebuild = new UnstableOrderedSet<>();
    private Object itemToSelect;
    boolean shouldRestoreSkin;
    SkinModel skinToRestore;
    private boolean needsAutoKey;
    public boolean isDragging;
    private final TreeDropValidator dropValidator;
    private final TreeReparentExecutor reparentExecutor;
    private final TreeAttachmentTransferExecutor attachmentTransferExecutor;

    public TreeHierarchyEditHelper(TreePanel panel) {
        this.treePanel = panel;
        this.selectionHistory = panel.selectionHistory;
        this.dropIndicator = new ImageWidget(EditorGlobals.skin.newDrawable("white", 0.0f, 0.59f, 1.0f, 1.0f));
        this.dropIndicator.setVisible(false);
        panel.treeContentTable.addActorAt(0, this.dropIndicator);
        this.setupModeOnlyTooltip = new Container(new HotkeyTooltip(EditorGlobals.localize("Drag and drop for this item is only available in setup mode")).table);
        this.setupModeOnlyTooltip.pad(7.0f);
        this.setupModeOnlyTooltip.pack();
        this.noSkinTooltip = new Container(new HotkeyTooltip(EditorGlobals.localize("No skin is selected")).table);
        this.noSkinTooltip.pad(7.0f);
        this.noSkinTooltip.pack();
        this.dropValidator = new TreeDropValidator(this, panel);
        this.reparentExecutor = new TreeReparentExecutor(this, panel);
        this.attachmentTransferExecutor = new TreeAttachmentTransferExecutor(this, panel);
        EditorGlobals.ui.dragAndDrop.addSource(new TreeDragSource(this, this.selectionHistory, panel));
        EditorGlobals.ui.dragAndDrop.addTarget(new Target(this.selectionHistory) {
            @Override
            public boolean drag(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
                if (dragSource.getActor() != selectionHistory) {
                    return false;
                }
                dragPayload.getDragActor().setVisible(true);
                dragPayload.setInvalidDragActor(null);
                return validateDrop(y, dragPayload, true);
            }

            @Override
            public void reset(Source dragSource, Payload dragPayload) {
                if (dragSource.getActor() != selectionHistory) {
                    return;
                }
                if (originalDrawOrder != null) {
                    ItemTreeNode itemTreeNode = (ItemTreeNode)((Array)dragPayload.getObject()).first();
                    SlotModel slotModel = ((DrawOrderEntryModel)itemTreeNode.getValue()).slotModel;
                    slotModel.skeleton.getActiveDrawOrder().clear();
                    slotModel.skeleton.getActiveDrawOrder().addAll(originalDrawOrder);
                    originalDrawOrder = null;
                }
                if (originalConstraints != null) {
                    ItemTreeNode itemTreeNode = (ItemTreeNode)((Array)dragPayload.getObject()).first();
                    ConstraintModel value = (ConstraintModel)itemTreeNode.getValue();
                    value.skeleton.constraints.clear();
                    value.skeleton.constraints.addAll(originalConstraints);
                    originalConstraints = null;
                }
                dropIndicator.setVisible(false);
                dragPayload.getDragActor().setVisible(false);
            }

            @Override
            public void drop(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
                Array<ItemTreeNode> draggedNodes = (Array)dragPayload.getObject();
                ItemTreeNode targetNode = TreeHierarchyEditHelper.this.targetNode;
                DiagnosticContext.addBreadcrumb("dnd|treestart " + DiagnosticContext.summarizeNodeTypes(draggedNodes) + " on [" + ((UndoableModel)targetNode.getValue()).getClass().getName() + "]");
                performDrop(draggedNodes);
            }
        });
        EditorGlobals.ui.dragAndDrop.addTarget(new ViewportDropTarget(this, EditorGlobals.ui.topBar, panel));
    }

    void dimInvalidTargets(Array<ItemTreeNode> nodes, Payload dragPayload) {
        this.dropValidator.dimInvalidTargets(nodes, dragPayload);
    }

    void dimAllNodes(Array<ItemTreeNode> nodes) {
        this.dropValidator.dimAllNodes(nodes);
    }

    void dimNodesOutsideSkeleton(Array<ItemTreeNode> nodes, SkeletonModel skeleton) {
        this.dropValidator.dimNodesOutsideSkeleton(nodes, skeleton);
    }

    void dimInvalidConstraintTargets(Array<ItemTreeNode> nodes, SkeletonModel skeleton, Array<ItemTreeNode> draggedNodes) {
        this.dropValidator.dimInvalidConstraintTargets(nodes, skeleton, draggedNodes);
    }

    public void restoreNodeColors() {
        this.dropValidator.restoreNodeColors();
    }

    boolean validateDrop(float y, Payload dragPayload, boolean notifyPayload) {
        return this.dropValidator.validateDrop(y, dragPayload, notifyPayload);
    }

    public boolean canDrop(Payload dragPayload, Actor targetActor, ItemTreeNode draggedNode, Object dragged, Object target, Array<ItemTreeNode> draggedNodes) {
        return this.dropValidator.canDrop(dragPayload, targetActor, draggedNode, dragged, target, draggedNodes);
    }

    void performDrop(Array<ItemTreeNode> draggedNodes) {
        Object target = this.targetNode.getValue();
        Object firstDragged = draggedNodes.first().getValue();
        if (!(firstDragged instanceof SkeletonModel)) {
            for (ItemTreeNode node : draggedNodes) {
                if (node.getValue() == target) {
                    return;
                }
            }
        }
        try (com.ownProject.rigflow.editor.model.ModelChangeScope scope = com.ownProject.rigflow.editor.model.ModelChangeScope.begin()) {
            UndoManager.beginGroup();
            UndoManager.setBatching(true);
            if (!EditorGlobals.editor.animateMode && firstDragged instanceof DrawOrderEntryModel) {
                Array<SlotModel> draggedSlots = new Array<>();
                for (ItemTreeNode node : draggedNodes) {
                    draggedSlots.add(((DrawOrderEntryModel)node.getValue()).slotModel);
                }
                ((DrawOrderEntryModel)firstDragged).getActiveSkeleton().updateDrawOrderKeys(this.originalDrawOrder, draggedSlots);
            }
            this.originalDrawOrder = null;
            this.originalConstraints = null;
            if (firstDragged instanceof SlotModel) {
                draggedNodes.sort(new Comparator<ItemTreeNode>() {
                    @Override
                    public int compare(ItemTreeNode first, ItemTreeNode second) {
                        return ModelComparator.slotOrderComparator.compare((SlotModel)first.getValue(), (SlotModel)second.getValue());
                    }
                });
            }
            SlotModel slotModel = null;
            if (target instanceof AttachmentModel) {
                slotModel = ((AttachmentModel)target).slot;
            } else if (target instanceof SlotModel) {
                slotModel = (SlotModel)target;
            } else if (target instanceof DrawOrderEntryModel) {
                slotModel = ((DrawOrderEntryModel)target).slotModel;
            }
            if (slotModel != null) {
                int count = draggedNodes.size;
                for (int j = 0; j < count; ++j) {
                    ItemTreeNode draggedNode = draggedNodes.get(j);
                    Object draggedObject = draggedNode.getValue();
                    if (!(draggedObject instanceof MeshAttachmentModel)) continue;
                    MeshAttachmentModel mesh = (MeshAttachmentModel)draggedObject;
                    if (mesh.slot == slotModel) continue;
                    Array linkedMeshes = mesh.linkedMeshes;
                    if (linkedMeshes.isEmpty()) continue;
                    for (int k = 0; k < count; ++k) {
                        ItemTreeNode linkedNode = draggedNodes.get(k);
                        if (!linkedMeshes.contains(linkedNode.getValue(), true)) continue;
                        draggedNodes.removeIndex(k);
                        --count;
                        --k;
                        if (k < j) {
                            --j;
                        }
                    }
                }
            }
            SkinModel targetSkin = null;
            if (firstDragged instanceof AttachmentModel && target instanceof SkinModel) {
                ItemTreeNode parent = (ItemTreeNode)this.targetNode.getParent();
                if (parent.getValue() instanceof SkinPlaceholderModel) {
                    targetSkin = (SkinModel)target;
                    this.shouldRestoreSkin = true;
                    this.skinToRestore = targetSkin.skeleton.skin;
                    target = parent.getValue();
                }
            }
            boolean isMultiple = draggedNodes.size > 1;
            if (isMultiple) {
                this.treePanel.saveAndSyncSelection();
            }
            for (ItemTreeNode draggedNode : draggedNodes) {
                if (targetSkin != null) {
                    targetSkin.skeleton.skin = targetSkin;
                }
                Object value = draggedNode.getValue();
                this.dropItem(draggedNode, value, target, isMultiple);
            }
            this.shouldRestoreSkin = false;
            this.skinToRestore = null;
            UndoManager.setBatching(false);
            this.finishDrop();
        }
    }

    public void finishDrop() {
        this.reparentExecutor.flushSlotMoves();
        this.reparentExecutor.clearBatchState();
        this.attachmentTransferExecutor.clearBatchState();
        if (this.bonesAddedToSkins.entryMap.notEmpty()) {
            UnstableOrderedSet<SkinModel> addedSkins = new UnstableOrderedSet<>();
            for (Entry<BoneModel, Array<SkinModel>> entry : this.bonesAddedToSkins) {
                SkinMembershipService.propagateBoneToSkins(entry.key, entry.value);
                addedSkins.addAll(entry.value);
            }
            SkinMembershipService.commitAndRebuildTrees(addedSkins.iterator().toArray());
            this.bonesAddedToSkins.clear(16);
        }
        if (this.needsAutoKey) {
            AnimationKeyStateManager.scheduleAutoKey(true);
            this.needsAutoKey = false;
        }
        if (this.skeletonsToRebuild.notEmpty()) {
            for (SkeletonModel skeleton : this.skeletonsToRebuild) {
                this.treePanel.rebuildSkeletonTree(skeleton, true, true);
            }
            this.skeletonsToRebuild.clear(4);
        }
        EditorGlobals.ui.updateToolbar();
        this.treePanel.setShowProperties(true);
        if (this.itemToSelect != null) {
            this.treePanel.selectItem(this.itemToSelect, true);
            this.itemToSelect = null;
        } else {
            this.treePanel.scrollToSelection(false);
        }
    }

    public void dropItem(ItemTreeNode draggedNode, Object dragged, Object target, boolean isMultiple) {
        DiagnosticContext.addBreadcrumb("dnd|tree [" + dragged.getClass().getName() + "] on [" + target.getClass().getName() + "]");
        if (dragged instanceof ConstraintModel) {
            ConstraintModel constraintModel = (ConstraintModel)dragged;
            if (target instanceof SkinModel) {
                ((SkinModel)target).addConstraint(constraintModel);
                this.skeletonsToRebuild.add(constraintModel.skeleton);
                return;
            }
            this.skeletonsToRebuild.add(constraintModel.skeleton);
            return;
        }
        if (dragged instanceof DrawOrderEntryModel) {
            SlotModel slot = ((DrawOrderEntryModel)dragged).slotModel;
            this.skeletonsToRebuild.add(slot.skeleton);
            this.needsAutoKey = true;
            return;
        }
        if (dragged instanceof SkeletonModel) {
            this.reparentExecutor.moveSkeleton((SkeletonModel)dragged, (SkeletonModel)target);
            return;
        }
        if (dragged instanceof SlotModel) {
            this.reparentExecutor.moveSlot(draggedNode, (SlotModel)dragged, (BoneModel)target, true);
            return;
        }
        if (dragged instanceof BoneModel) {
            BoneModel bone = (BoneModel)dragged;
            if (target instanceof SkinModel) {
                SkinModel skinModel = (SkinModel)target;
                if (skinModel.addBone(bone)) {
                    this.bonesAddedToSkins.add(bone, skinModel);
                    this.skeletonsToRebuild.add(skinModel.skeleton);
                }
                return;
            }
            this.reparentExecutor.moveBone(draggedNode, bone, (BoneModel)target);
            return;
        }
        if (dragged instanceof AudioFileItem) {
            AudioFileItem audioFileItem = (AudioFileItem)dragged;
            if (target instanceof EventModel) {
                EventModel eventModel = (EventModel)target;
                UndoManager.record(eventModel);
                if (eventModel.name.equals(eventModel.audioPath)) {
                    eventModel.setItemName(EditorGlobals.uniqueName(audioFileItem.name, audioFileItem.folderNode.skeletonModel.events, null), true);
                } else if (eventModel.name.equals(EditorGlobals.removeExtension(eventModel.audioPath))) {
                    eventModel.setItemName(EditorGlobals.uniqueName(EditorGlobals.removeExtension(audioFileItem.name), audioFileItem.folderNode.skeletonModel.events, null), true);
                }
                eventModel.audioPath = audioFileItem.relativePath;
                this.skeletonsToRebuild.add(eventModel.skeleton);
                this.itemToSelect = eventModel;
            } else {
                this.treePanel.propertyPanels.eventCreationPanel.setAudioFileItem((AudioFileItem)dragged);
                this.treePanel.propertyPanels.eventCreationPanel.newEventButton.toggle();
            }
            return;
        }
        if (dragged instanceof ImageFileItem) {
            ImageFileItem imageFileItem = (ImageFileItem)dragged;
            if (target instanceof AttachmentModel && target instanceof RenamableItem) {
                this.attachmentTransferExecutor.replaceAttachmentImage(imageFileItem, (AttachmentModel)target, (RenamableItem)target);
                return;
            }
            dragged = imageFileItem.regionAttachmentModel;
        }
        if (dragged instanceof AttachmentModel) {
            this.attachmentTransferExecutor.moveAttachment((AttachmentModel)dragged, target, isMultiple);
            return;
        }
        if (dragged instanceof TreeFolderModel) {
            TreeFolderModel folder = (TreeFolderModel)dragged;
            TreeFolderModel parentFolder = target instanceof TreeFolderModel ? (TreeFolderModel)target : folder.getRoot();
            parentFolder.addFolder(folder);
            this.skeletonsToRebuild.add(folder.skeleton);
            return;
        }
        if (dragged instanceof HierarchyModel) {
            HierarchyModel hierarchyModel = (HierarchyModel)dragged;
            TreeFolderModel parentFolder = target instanceof TreeFolderModel ? (TreeFolderModel)target : hierarchyModel.getFolder().getRoot();
            parentFolder.addItem(hierarchyModel, true);
            this.skeletonsToRebuild.add(parentFolder.skeleton);
        }
    }
}

