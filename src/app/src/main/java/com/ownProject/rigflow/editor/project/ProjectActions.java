package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.utils.Selection;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SkeletonAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.path.PolygonEditMode;
import com.ownProject.rigflow.editor.properties.bone.SplitBonesDialog;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.SelectionHistory;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.dialog.ConfirmDialog;
import com.ownProject.rigflow.editor.ui.dialog.DeleteSelectionConfirmDialog;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import com.ownProject.rigflow.editor.ui.dialog.NewAttachmentNameDialog;
import com.ownProject.rigflow.editor.ui.dialog.NewSkinDialog;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.concurrent.atomic.AtomicReference;

public final class ProjectActions {
    public SelectionHistory selectionHistory;
    public Selection<ItemTreeNode> uiSelection;
    public TreePanel treePanel;
    public float splitBoneCount = 4.0f;
    public boolean splitNested;
    public boolean splitFibonacci;

    public ProjectActions(TreePanel panel) {
        this.treePanel = panel;
        this.selectionHistory = panel.selectionHistory;
        this.uiSelection = panel.uiSelection;
        EditorGlobals.projectActions = this;
    }

    public void confirmDeleteSkeletons() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this entire skeleton?") : EditorGlobals.localize("Are you sure you want to delete these entire skeletons?");
        DeleteSelectionConfirmDialog.forSkeletons(this, EditorGlobals.localize("Confirm Delete")).text(message).show(EditorGlobals.stage);
    }

    public void confirmDeleteSlots() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        int attachmentCount = 0;
        for (ItemTreeNode itemTreeNode : this.uiSelection.toArray()) {
            Object selectedObject = itemTreeNode.getValue();
            SlotModel slot = selectedObject instanceof SlotModel ? (SlotModel)selectedObject : ((DrawOrderEntryModel)selectedObject).slotModel;
            for (AttachmentModel attachment : slot.skeleton.attachments) {
                if (attachment.slot == slot) {
                    ++attachmentCount;
                }
            }
        }
        String message;
        if (attachmentCount == 0) {
            message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this slot?") : EditorGlobals.localize("Are you sure you want to delete these slots?");
        } else {
            message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this slot and its attachments?") : EditorGlobals.localize("Are you sure you want to delete these slots and their attachments?");
        }
        DeleteSelectionConfirmDialog.forSlots(this, EditorGlobals.localize("Confirm Delete")).text(message).show(EditorGlobals.stage);
    }

    public void confirmDeleteAnimations() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this animation?") : EditorGlobals.localize("Are you sure you want to delete these animations?");
        DeleteSelectionConfirmDialog.forAnimations(this, EditorGlobals.localize("Confirm Delete")).text(message).show(EditorGlobals.stage);
    }

    public void confirmDeleteFolders() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this folder?") : EditorGlobals.localize("Are you sure you want to delete these folders?");
        new ConfirmDialog(EditorGlobals.localize("Confirm Delete")) {
            @Override
            public void onResult(Object result) {
                if (!((Boolean)result)) {
                    return;
                }
                if (uiSelection.isEmpty()) {
                    return;
                }
                UndoManager.beginGroup();
                Array.ArrayIterator<ItemTreeNode> arrayIterator = selectionHistory.getSelection().toArray().iterator();
                while (arrayIterator.hasNext()) {
                    ItemTreeNode itemTreeNode = arrayIterator.next();
                    ((TreeFolderModel)itemTreeNode.getValue()).delete();
                }
                uiSelection.clear();
                treePanel.rebuildAllTrees(true);
                EditorGlobals.actions.clearSelection();
            }
        }.text(message).show(EditorGlobals.stage);
    }

    public void confirmDeleteIkConstraints() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this IK constraint?") : EditorGlobals.localize("Are you sure you want to delete these IK constraints?");
        new ConfirmDialog(EditorGlobals.localize("Confirm Delete")) {
            @Override
            public void onResult(Object result) {
                if (!((Boolean)result)) {
                    return;
                }
                if (uiSelection.isEmpty()) {
                    return;
                }
                UndoManager.beginGroup();
                Array.ArrayIterator<ItemTreeNode> arrayIterator = selectionHistory.getSelection().toArray().iterator();
                while (arrayIterator.hasNext()) {
                    ItemTreeNode itemTreeNode = arrayIterator.next();
                    ((IkConstraintModel)itemTreeNode.getValue()).delete();
                }
                uiSelection.clear();
                treePanel.rebuildAllTrees(true);
                EditorGlobals.actions.clearSelection();
            }
        }.text(message).show(EditorGlobals.stage);
    }

    public void confirmDeleteTransformConstraints() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this transform constraint?") : EditorGlobals.localize("Are you sure you want to delete these transform constraints?");
        new ConfirmDialog(EditorGlobals.localize("Confirm Delete")) {
            @Override
            public void onResult(Object result) {
                if (!((Boolean)result)) {
                    return;
                }
                if (uiSelection.isEmpty()) {
                    return;
                }
                UndoManager.beginGroup();
                Array.ArrayIterator<ItemTreeNode> arrayIterator = selectionHistory.getSelection().toArray().iterator();
                while (arrayIterator.hasNext()) {
                    ItemTreeNode itemTreeNode = arrayIterator.next();
                    ((TransformConstraintModel)itemTreeNode.getValue()).delete();
                }
                uiSelection.clear();
                treePanel.rebuildAllTrees(true);
                EditorGlobals.actions.clearSelection();
            }
        }.text(message).show(EditorGlobals.stage);
    }

    public void confirmDeletePathConstraints() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this path constraint?") : EditorGlobals.localize("Are you sure you want to delete these path constraints?");
        new ConfirmDialog(EditorGlobals.localize("Confirm Delete")) {
            @Override
            public void onResult(Object result) {
                if (!((Boolean)result)) {
                    return;
                }
                if (uiSelection.isEmpty()) {
                    return;
                }
                UndoManager.beginGroup();
                Array.ArrayIterator<ItemTreeNode> arrayIterator = selectionHistory.getSelection().toArray().iterator();
                while (arrayIterator.hasNext()) {
                    ItemTreeNode itemTreeNode = arrayIterator.next();
                    PathConstraintModel pathConstraintModel = (PathConstraintModel)itemTreeNode.getValue();
                    pathConstraintModel.skeleton.deletePathConstraint(pathConstraintModel);
                }
                uiSelection.clear();
                treePanel.rebuildAllTrees(true);
                EditorGlobals.actions.clearSelection();
            }
        }.text(message).show(EditorGlobals.stage);
    }

    public void confirmDeleteSkins() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this skin?") : EditorGlobals.localize("Are you sure you want to delete these skins?");
        DeleteSelectionConfirmDialog.forSkins(this, EditorGlobals.localize("Confirm Delete")).text(message).show(EditorGlobals.stage);
    }

    public void confirmDeleteEvents() {
        if (this.uiSelection.isEmpty()) {
            return;
        }
        String message = this.uiSelection.items().size == 1 ? EditorGlobals.localize("Are you sure you want to delete this event?") : EditorGlobals.localize("Are you sure you want to delete these events?");
        DeleteSelectionConfirmDialog.forEvents(this, EditorGlobals.localize("Confirm Delete")).text(message).show(EditorGlobals.stage);
    }

    private TimelineGroupModel getOrCreateTimelineGroup(AnimationModel animation, BoneModel bone) {
        TimelineGroupModel timelineGroupModel = animation.getBoneTimelineGroup(bone);
        if (timelineGroupModel == null) {
            timelineGroupModel = new TimelineGroupModel();
            UndoManager.record(animation.summaryRebuildAction);
            UndoManager.record(animation.timelineGroups);
            animation.timelineGroups.add(timelineGroupModel);
        }
        timelineGroupModel.animation = animation;
        timelineGroupModel.bone = bone;
        return timelineGroupModel;
    }

    public BoneModel duplicateBone(BoneModel bone, BoneModel newParent, boolean duplicateTimelines, ObjectMap<BoneModel, BoneModel> boneMap, Array<EditorModelBase> newAttachments) {
        BoneModel newBone = new BoneModel(bone, bone.skeleton, newParent);
        String baseName = bone.name;
        newBone.name = EditorGlobals.uniqueName(baseName, bone.skeleton.bones, null);
        UndoManager.record(bone.skeleton.bones);
        bone.skeleton.addBone(newBone);
        newBone.updateRuntimeBones();
        Array<SlotModel> slots = new Array<>(bone.skeleton.slots);
        int slotCount = slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slot = slots.get(j);
            if (slot.bone != bone) continue;
            this.duplicateSlot(slot, newBone, duplicateTimelines, newAttachments);
        }
        Array<BoneModel> children = new Array<>(bone.skeleton.bones);
        int boneCount = children.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel child = children.get(j);
            if (child.parent != bone) continue;
            this.duplicateBone(child, newBone, duplicateTimelines, boneMap, newAttachments);
        }
        if (duplicateTimelines) {
            for (AnimationModel animation : bone.skeleton.animations) {
                boolean modified = false;
                int groupCount = animation.timelineGroups.size;
                for (int groupIndex = 0; groupIndex < groupCount; ++groupIndex) {
                    TimelineGroupModel timelineGroup = animation.timelineGroups.get(groupIndex);
                    if (timelineGroup.bone != bone) continue;
                    int timelineCount = timelineGroup.timelines.size;
                    for (int j = 0; j < timelineCount; ++j) {
                        TimelineModel timelineModel = timelineGroup.timelines.get(j);
                        if (timelineModel.timelineClass != RotateTimeline.class && timelineModel.timelineClass != TranslateTimeline.class && timelineModel.timelineClass != ScaleTimeline.class && timelineModel.timelineClass != ShearTimeline.class) continue;
                        TimelineGroupModel newGroup = this.getOrCreateTimelineGroup(animation, newBone);
                        TimelineModel newTimeline = new TimelineModel(timelineModel, newGroup, true);
                        UndoManager.record(newGroup.timelines);
                        newGroup.timelines.add(newTimeline);
                        EditorGlobals.sort.sort(newGroup.timelines, ModelComparator.timelineComparator);
                        newGroup.refreshTimeline();
                        modified = true;
                    }
                }
                if (modified) {
                    animation.rebuildAnimation();
                }
            }
        }
        if (boneMap != null) {
            boneMap.put(bone, newBone);
        }
        return newBone;
    }

    public SlotModel duplicateSlot(SlotModel source, BoneModel bone, boolean duplicateTimelines, Array<EditorModelBase> newAttachments) {
        SlotModel newSlot = new SlotModel(source, source.skeleton);
        String baseName = source.name;
        newSlot.name = EditorGlobals.uniqueName(baseName, source.skeleton.slots, null);
        Array<SlotModel> slotsWithCopy = new Array<>(source.skeleton.slots);
        slotsWithCopy.add(newSlot);
        UndoManager.record(source.skeleton.slots);
        UndoManager.record(source.skeleton.drawOrder);
        source.skeleton.slots.insert(source.skeleton.getSlotIndex(source) + 1, newSlot);
        source.skeleton.drawOrder.insert(source.skeleton.drawOrder.indexOf(source, true) + 1, newSlot);
        Array<SlotModel> movedSlots = new Array<>();
        movedSlots.add(newSlot);
        source.skeleton.updateDrawOrderKeys(slotsWithCopy, movedSlots);
        newSlot.changeBone(bone);
        Array<AttachmentModel> attachments = new Array<>(source.skeleton.attachments);
        Array<AttachmentModel> copiedAttachments = new Array<>();
        int count = attachments.size;
        for (int index = 0; index < count; ++index) {
            AttachmentModel original = attachments.get(index);
            if (original.slot != source || original.hasSkinPlaceholder()) continue;
            AttachmentModel attachmentCopy = this.duplicateAttachment(original, newSlot, false, duplicateTimelines, copiedAttachments);
            if (original == source.activeAttachment) {
                newSlot.activeAttachment = attachmentCopy;
            }
            if (original != source.animateAttachment) continue;
            newSlot.animateAttachment = attachmentCopy;
        }
        if (newAttachments != null) {
            newAttachments.addAll(copiedAttachments);
        }
        count = copiedAttachments.size;
        for (int index = 0; index < count; ++index) {
            AttachmentModel copied = copiedAttachments.get(index);
            if (!(copied instanceof MeshAttachmentModel)) continue;
            MeshAttachmentModel mesh = (MeshAttachmentModel)copied;
            if (mesh.isUnlinkedMesh()) continue;
            mesh.parentMesh.linkedMeshes.removeValue(mesh, true);
            mesh.setParentMesh((MeshAttachmentModel)newSlot.skeleton.findAttachmentModel(newSlot, mesh.parentMesh.name, mesh.parentMesh.skinPlaceholder, mesh.parentMesh.skin));
        }
        if (duplicateTimelines) {
            for (AnimationModel animation : source.skeleton.animations) {
                boolean modified = false;
                int groupCount = animation.timelineGroups.size;
                for (int j = 0; j < groupCount; ++j) {
                    TimelineGroupModel timelineGroup = animation.timelineGroups.get(j);
                    int timelineCount = timelineGroup.timelines.size;
                    for (int k = 0; k < timelineCount; ++k) {
                        TimelineModel timelineModel = timelineGroup.timelines.get(k);
                        if (timelineModel.slot != source || timelineModel.timelineClass != TwoColorTimeline.class && timelineModel.timelineClass != AttachmentTimeline.class) continue;
                        TimelineGroupModel timelineGroupModel = this.getOrCreateTimelineGroup(animation, bone);
                        TimelineModel newTimeline = new TimelineModel(timelineModel, timelineGroupModel, true);
                        newTimeline.slot = newSlot;
                        if (timelineModel.timelineClass == AttachmentTimeline.class) {
                            int keyCount = newTimeline.keys.size;
                            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                                AnimationKey animationKey = newTimeline.keys.get(keyIndex);
                                if (animationKey.attachmentModel == null) continue;
                                animationKey.attachmentModel = newSlot.skeleton.findAttachmentModel(newSlot, animationKey.attachmentModel.name);
                            }
                        }
                        UndoManager.record(timelineGroupModel.timelines);
                        timelineGroupModel.timelines.add(newTimeline);
                        EditorGlobals.sort.sort(timelineGroupModel.timelines, ModelComparator.timelineComparator);
                        timelineGroupModel.refreshTimeline();
                        modified = true;
                    }
                }
                if (modified) {
                    animation.rebuildAnimation();
                }
            }
        }
        return newSlot;
    }

    public AttachmentModel duplicateAttachment(AttachmentModel source, SlotModel slot, boolean detachFromPlaceholder, boolean duplicateTimelines, Array<AttachmentModel> newAttachments) {
        AttachmentModel copy = AttachmentModel.copyAttachment(source, slot.skeleton);
        if (detachFromPlaceholder) {
            copy.removeFromSkinPlaceholder();
        }
        String name = source.name;
        if (!copy.hasSkinPlaceholder()) {
            name = EditorGlobals.uniqueName(name, slot.skeleton.attachments, slot);
        }
        copy.name = name;
        copy.slot = slot;
        UndoManager.record(slot.skeleton.attachments);
        slot.skeleton.attachments.add(copy);
        EditorGlobals.refreshItemName(copy);
        if (source instanceof RenamableItem) {
            ((RenamableItem)copy).setImagePath(((RenamableItem)source).getResolvedImagePath());
        }
        if (source instanceof SkinPlaceholderModel) {
            int skinCount = slot.skeleton.skins.size;
            for (int j = 0; j < skinCount; ++j) {
                SkinModel skin = slot.skeleton.skins.get(j);
                int count = skin.attachments.size;
                for (int index = 0; index < count; ++index) {
                    AttachmentModel item = skin.attachments.get(index);
                    if (item.skinPlaceholder != source) continue;
                    AttachmentModel skinAttachmentCopy = this.duplicateAttachment(item, slot, false, duplicateTimelines, newAttachments);
                    skinAttachmentCopy.skinPlaceholder = (SkinPlaceholderModel)copy;
                    if (skinAttachmentCopy instanceof RenamableItem) {
                        ((RenamableItem)skinAttachmentCopy).setImagePath(((RenamableItem)item).getImagePath());
                    }
                    UndoManager.record(skin.attachments);
                    skin.attachments.add(skinAttachmentCopy);
                    skinAttachmentCopy.skin = skin;
                }
            }
        }
        if (duplicateTimelines && copy instanceof VertexAttachmentModel) {
            for (AnimationModel animation : source.getActiveSkeleton().animations) {
                boolean modified = false;
                int groupCount = animation.timelineGroups.size;
                for (int groupIndex = 0; groupIndex < groupCount; ++groupIndex) {
                    TimelineGroupModel timelineGroup = animation.timelineGroups.get(groupIndex);
                    int timelineCount = timelineGroup.timelines.size;
                    for (int j = 0; j < timelineCount; ++j) {
                        TimelineModel timelineModel = timelineGroup.timelines.get(j);
                        if (timelineModel.slot != source.slot || timelineModel.timelineClass != DeformTimeline.class || timelineModel.targetAttachment != source) continue;
                        TimelineGroupModel newGroup = this.getOrCreateTimelineGroup(animation, slot.bone);
                        TimelineModel newTimeline = new TimelineModel(timelineModel, newGroup, true);
                        newTimeline.slot = slot;
                        newTimeline.targetAttachment = (VertexAttachmentModel)copy;
                        UndoManager.record(newGroup.timelines);
                        newGroup.timelines.add(newTimeline);
                        EditorGlobals.sort.sort(newGroup.timelines, ModelComparator.timelineComparator);
                        newGroup.refreshTimeline();
                        modified = true;
                    }
                }
                if (modified) {
                    animation.rebuildAnimation();
                }
            }
        }
        if (newAttachments != null) {
            newAttachments.add(copy);
        }
        return copy;
    }

    public void showNewBoundingBoxDialog(BoneModel bone, SlotModel slot, SkinPlaceholderModel placeholder) {
        new NewAttachmentNameDialog(EditorGlobals.localize("New Bounding Box"), EditorGlobals.localize("Enter a name to create a new bounding box:"), bone, slot, placeholder) {
            @Override
            public void applyName(String name) {
                UndoManager.setUnlimitedHistory(false);
                UndoManager.setBatching(true);
                int undoMark = UndoManager.getLatestRecordId();
                BoundingBoxAttachmentModel boundingBox = new BoundingBoxAttachmentModel();
                boundingBox.name = name;
                boundingBox.resetWeights();
                if (this.targetSlot == null) {
                    this.targetSlot = createSlotModel(this, this.boneModel, name, boundingBox, false);
                    if (this.targetSlot == null) {
                        UndoManager.setUnlimitedHistory(true);
                        UndoManager.setBatching(false);
                        return;
                    }
                    UndoManager.unrecord(boundingBox);
                } else {
                    boundingBox.slot = this.targetSlot;
                    UndoManager.beginAndRecord(this.targetSlot.skeleton.attachments);
                    this.targetSlot.skeleton.attachments.add(boundingBox);
                    EditorGlobals.refreshItemName(boundingBox);
                    boundingBox.slot.setCurrentAttachment(boundingBox, false);
                }
                boundingBox.weights.addBone(this.boneModel, 1.0f, false);
                if (this.skinPlaceholderModel != null) {
                    treePanel.treeHierarchyHelper.dropItem(null, boundingBox, this.skinPlaceholderModel, false);
                    treePanel.treeHierarchyHelper.finishDrop();
                    this.skinPlaceholderModel.slot.setCurrentAttachment(this.skinPlaceholderModel, true);
                }
                UndoManager.setBatching(false);
                SkeletonModel skeleton = this.targetSlot.skeleton;
                treePanel.rebuildSkeletonTree(skeleton, true, true);
                treePanel.selectItem(boundingBox, true);
                EditorGlobals.ui.updateToolbar();
                boundingBox.updateAttachment();
                treePanel.propertyPanels.boundingBoxEditPanel.setAttachmentModel(boundingBox);
                ImageTextButton imageTextButton = treePanel.propertyPanels.boundingBoxEditPanel.editBoundingBoxButton;
                if (imageTextButton.isChecked()) {
                    imageTextButton.toggle();
                }
                imageTextButton.toggle();
                ((PolygonEditMode)EditorGlobals.editor.selectionMgr).startRecordId = undoMark;
                PolygonEditMode.polygonEditToolbar.editButton.toggle();
            }
        }.show(EditorGlobals.stage);
    }

    public void showNewClippingDialog(BoneModel bone, SlotModel slot, SkinPlaceholderModel placeholder) {
        new NewAttachmentNameDialog(EditorGlobals.localize("New Clipping Attachment"), EditorGlobals.localize("Enter a name to create a new clipping attachment:"), bone, slot, placeholder) {
            @Override
            public void applyName(String name) {
                UndoManager.setUnlimitedHistory(false);
                UndoManager.setBatching(true);
                int undoMark = UndoManager.getLatestRecordId();
                ClippingAttachmentModel clipping = new ClippingAttachmentModel();
                clipping.name = name;
                clipping.resetWeights();
                if (this.targetSlot == null) {
                    this.targetSlot = createSlotModel(this, this.boneModel, name, clipping, true);
                    if (this.targetSlot == null) {
                        UndoManager.setUnlimitedHistory(true);
                        UndoManager.setBatching(false);
                        return;
                    }
                    UndoManager.unrecord(clipping);
                } else {
                    clipping.slot = this.targetSlot;
                    UndoManager.beginAndRecord(this.targetSlot.skeleton.attachments);
                    this.targetSlot.skeleton.attachments.add(clipping);
                    EditorGlobals.refreshItemName(clipping);
                    clipping.slot.setCurrentAttachment(clipping, false);
                }
                clipping.weights.addBone(this.boneModel, 1.0f, false);
                if (this.skinPlaceholderModel != null) {
                    treePanel.treeHierarchyHelper.dropItem(null, clipping, this.skinPlaceholderModel, false);
                    treePanel.treeHierarchyHelper.finishDrop();
                    this.skinPlaceholderModel.slot.setCurrentAttachment(this.skinPlaceholderModel, true);
                }
                UndoManager.setBatching(false);
                SkeletonModel skeleton = this.targetSlot.skeleton;
                treePanel.rebuildSkeletonTree(skeleton, true, true);
                treePanel.selectItem(clipping, true);
                EditorGlobals.ui.updateToolbar();
                clipping.updateAttachment();
                treePanel.propertyPanels.clippingEditPanel.setClipping(clipping);
                ImageTextButton imageTextButton = treePanel.propertyPanels.clippingEditPanel.editClippingButton;
                if (imageTextButton.isChecked()) {
                    imageTextButton.toggle();
                }
                imageTextButton.toggle();
                ((PolygonEditMode)EditorGlobals.editor.selectionMgr).startRecordId = undoMark;
                PolygonEditMode.polygonEditToolbar.editButton.toggle();
            }
        }.show(EditorGlobals.stage);
    }

    public void showNewPointDialog(BoneModel bone, SlotModel slot, SkinPlaceholderModel placeholder) {
        new NewAttachmentNameDialog(EditorGlobals.localize("New Point"), EditorGlobals.localize("Enter a name to create a new point:"), bone, slot, placeholder) {
            @Override
            public void applyName(String inputName) {
                UndoManager.setBatching(true);
                PointAttachmentModel pointAttachmentModel = new PointAttachmentModel();
                pointAttachmentModel.name = inputName;
                if (this.targetSlot == null) {
                    this.targetSlot = createSlotModel(this, this.boneModel, inputName, pointAttachmentModel, false);
                    if (this.targetSlot == null) {
                        UndoManager.setBatching(false);
                        return;
                    }
                    UndoManager.unrecord(pointAttachmentModel);
                } else {
                    pointAttachmentModel.slot = this.targetSlot;
                    UndoManager.beginAndRecord(this.targetSlot.skeleton.attachments);
                    this.targetSlot.skeleton.attachments.add(pointAttachmentModel);
                    EditorGlobals.refreshItemName(pointAttachmentModel);
                    pointAttachmentModel.slot.setCurrentAttachment(pointAttachmentModel, false);
                }
                if (this.skinPlaceholderModel != null) {
                    treePanel.treeHierarchyHelper.dropItem(null, pointAttachmentModel, this.skinPlaceholderModel, false);
                    treePanel.treeHierarchyHelper.finishDrop();
                    this.skinPlaceholderModel.slot.setCurrentAttachment(this.skinPlaceholderModel, true);
                }
                UndoManager.setBatching(false);
                treePanel.rebuildSkeletonTree(this.targetSlot.skeleton);
                treePanel.selectItem(pointAttachmentModel, true);
                EditorGlobals.ui.updateToolbar();
            }
        }.show(EditorGlobals.stage);
    }

    public void showNewPathDialog(BoneModel bone, SlotModel slot, SkinPlaceholderModel placeholder) {
        new NewPathNameDialog(this, EditorGlobals.localize("New Path"), EditorGlobals.localize("Enter a name to create a new path:"), bone, slot, placeholder).show(EditorGlobals.stage);
    }

    public void showNewSkinDialog(SkeletonModel skeletonModel, TreeFolderModel treeFolderModel) {
        new NewSkinDialog(this, EditorGlobals.localize("New Skin"), EditorGlobals.localize("Enter a name to create a new skin:"), null, treeFolderModel, skeletonModel).show(EditorGlobals.stage);
    }

    public NameInputDialog showNewSkinPlaceholderDialog(BoneModel bone, SlotModel slot, AttachmentModel attachment, AtomicReference<SkinPlaceholderModel> placeholderResult, Runnable onCreated) {
        return (NameInputDialog)new NewSkinPlaceholderNameDialog(this, EditorGlobals.localize("New Skin Placeholder"), EditorGlobals.localize("Enter a name to create a new skin placeholder:"), null, slot, attachment, placeholderResult, bone, onCreated).show(EditorGlobals.stage);
    }

    public SkinPlaceholderModel createSkinPlaceholder(String name, SlotModel slot) {
        SkinPlaceholderModel placeholder = new SkinPlaceholderModel();
        placeholder.name = name;
        placeholder.slot = slot;
        UndoManager.record(slot.skeleton.attachments);
        slot.skeleton.attachments.add(placeholder);
        EditorGlobals.refreshItemName(placeholder);
        return placeholder;
    }

    public void showNewSkeletonAttachmentDialog(BoneModel bone, SlotModel slot, SkinPlaceholderModel placeholder) {
        new NewAttachmentNameDialog(EditorGlobals.localize("New Skeleton Attachment"), EditorGlobals.localize("Enter a name to create a new skeleton attachment:"), bone, slot, placeholder) {
            @Override
            public void applyName(String inputName) {
                SkeletonAttachmentModel attachment = new SkeletonAttachmentModel();
                attachment.name = inputName;
                if (this.targetSlot == null) {
                    createSlotModel(this, this.boneModel, inputName, attachment, false);
                } else {
                    attachment.slot = this.targetSlot;
                    UndoManager.record(this.targetSlot.skeleton.attachments);
                    this.targetSlot.skeleton.attachments.add(attachment);
                    EditorGlobals.refreshItemName(attachment);
                    attachment.slot.setCurrentAttachment(attachment, true);
                    if (this.skinPlaceholderModel != null) {
                        treePanel.treeHierarchyHelper.dropItem(null, attachment, this.skinPlaceholderModel, false);
                        treePanel.treeHierarchyHelper.finishDrop();
                        this.skinPlaceholderModel.slot.setCurrentAttachment(this.skinPlaceholderModel, true);
                    }
                    SkeletonModel skeleton = this.targetSlot.skeleton;
                    treePanel.rebuildSkeletonTree(skeleton, true, true);
                    treePanel.selectItem(attachment, true);
                    EditorGlobals.ui.updateToolbar();
                }
            }
        }.show(EditorGlobals.stage);
    }

    public SlotModel createSlotModel(EditorDialog dialog, BoneModel parentBone, String name, AttachmentModel attachment, boolean insertFirst) {
        if (parentBone == null) {
            throw new IllegalArgumentException("bone cannot be null.");
        }
        if (!dialog.validateNameNotEmpty(dialog, name)) {
            return null;
        }
        if (!EditorDialog.validateUniqueNameIn(dialog, name, null, parentBone.skeleton.slots, EditorGlobals.localize("A slot with this name already exists.\nPlease enter a unique slot name."))) {
            return null;
        }
        SlotModel slot = new SlotModel();
        slot.skeleton = parentBone.skeleton;
        slot.bone = parentBone;
        slot.name = name.trim();
        slot.syncRuntimeSlot();
        int insertIndex = -46040;
        UndoManager.beginGroup();
        UndoManager.record(parentBone.skeleton.slots);
        UndoManager.record(parentBone.skeleton.drawOrder);
        insertIndex = attachment == null ? -1 : parentBone.skeleton.slots.indexOf(attachment.slot, true);
        if (insertIndex == -1) {
            insertIndex = insertFirst ? 0 : parentBone.skeleton.slots.size;
        }
        parentBone.skeleton.slots.insert(insertIndex, slot);
        parentBone.skeleton.drawOrder.insert(insertIndex, slot);
        this.treePanel.rebuildSkeletonTree(slot.skeleton);
        if (attachment != null) {
            this.treePanel.treeHierarchyHelper.dropItem(null, attachment, slot, false);
            this.treePanel.treeHierarchyHelper.finishDrop();
        } else {
            SlotModel selection = slot;
            this.treePanel.selectItem(selection, true);
        }
        EditorGlobals.ui.updateToolbar();
        return slot;
    }

    public void showNewFolderDialog(SkeletonModel skeletonModel, TreeFolderModel parentFolder, HierarchyModel ... children) {
        if (parentFolder == null) {
            throw new IllegalArgumentException("parent cannot be null.");
        }
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.setChecked(false);
        new NewFolderNameDialog(this, EditorGlobals.localize("New Folder"), EditorGlobals.localize("Enter a name to create a new folder:"), null, skeletonModel, parentFolder, children).show(EditorGlobals.stage);
    }

    public void showNewEventDialog(SkeletonModel skeletonModel, TreeFolderModel treeFolderModel) {
        new NewEventNameDialog(this, EditorGlobals.localize("New Event"), EditorGlobals.localize("Enter a name to create a new event:"), null, treeFolderModel, skeletonModel).show(EditorGlobals.stage);
    }

    public void showNewAnimationDialog(SkeletonModel skeletonModel, TreeFolderModel treeFolderModel) {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.setChecked(false);
        new NewAnimationNameDialog(this, EditorGlobals.localize("New Animation#startcaps"), EditorGlobals.localize("Enter a name to create a new animation:"), null, treeFolderModel, skeletonModel).show(EditorGlobals.stage);
    }

    public void showRenameSkinDialog(SkinModel skinModel) {
        RenameNamedItemDialog.forSkin(this, skinModel).show(EditorGlobals.stage);
    }

    public void showRenameFolderDialog(TreeFolderModel treeFolderModel) {
        new RenameFolderDialog(this, EditorGlobals.localize("Rename Folder"), EditorGlobals.localize("Enter a new name for the folder:"), treeFolderModel, treeFolderModel).show(EditorGlobals.stage);
    }

    public void showSplitBonesDialog(Array<BoneModel> bones) {
        NumericSlider boneCountSlider = new NumericSlider("bones", 2.0f, 20.0f, 1.0f);
        boneCountSlider.isIntegerOnly = true;
        boneCountSlider.maxValue = 150.0f;
        EditorCheckBox nestedCheckBox = new EditorCheckBox(EditorGlobals.localize("Nested"));
        EditorCheckBox fibonacciCheckBox = new EditorCheckBox(EditorGlobals.localize("Fibonacci"));
        new EditorTooltip(nestedCheckBox, EditorGlobals.localizeTooltip("Each bone is a child of the previous bone"));
        new EditorTooltip(fibonacciCheckBox, EditorGlobals.localizeTooltip("Each bone is smaller than the previous bone"));
        boneCountSlider.setValue(this.splitBoneCount);
        nestedCheckBox.setChecked(this.splitNested);
        fibonacciCheckBox.setChecked(this.splitFibonacci);
        Dialog dialog = new SplitBonesDialog(this, EditorGlobals.localize("Split"), boneCountSlider, nestedCheckBox, fibonacciCheckBox, bones).text(EditorGlobals.localize("Enter the number of bones for the split:")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        dialog.getContentTable().row();
        dialog.getContentTable().add(boneCountSlider).row();
        dialog.getContentTable().add(EditorGlobals.rowTable(12, nestedCheckBox, fibonacciCheckBox)).padTop(-1.0f);
        dialog.show(EditorGlobals.stage);
    }
}

