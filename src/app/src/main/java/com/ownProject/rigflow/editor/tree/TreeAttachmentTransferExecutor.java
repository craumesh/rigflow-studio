package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.SetAttachmentParentDialog;
import com.ownProject.rigflow.editor.properties.slot.SetSlotParentDialog;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

/**
 * Transfers, reparents, and replaces attachments across slots, skin placeholders, and skeletons.
 */
final class TreeAttachmentTransferExecutor {
    private final TreeHierarchyEditHelper helper;
    private final TreePanel treePanel;
    private final ObjectMap<MeshAttachmentModel, MeshAttachmentModel> copiedMeshes = new ObjectMap<>();

    TreeAttachmentTransferExecutor(TreeHierarchyEditHelper helper, TreePanel treePanel) {
        this.helper = helper;
        this.treePanel = treePanel;
    }

    void clearBatchState() {
        this.copiedMeshes.clear(16);
    }

    void replaceAttachmentImage(ImageFileItem imageFileItem, AttachmentModel attachment, RenamableItem renamableItem) {
        Array<AttachmentModel> slotAttachments = new Array<>();
        SlotModel slot = attachment.slot;
        for (AttachmentModel other : slot.skeleton.attachments) {
            if (other.slot != slot || other.skinPlaceholder != null) continue;
            slotAttachments.add(other);
        }
        UndoManager.record(attachment);
        String imageName = imageFileItem.parentPath + imageFileItem.name;
        if (attachment.hasSkinPlaceholder() || EditorDialog.validateUniqueNameIn(null, imageName, attachment, slotAttachments, null)) {
            attachment.setItemName(imageName, true);
            renamableItem.setImagePath("");
        } else {
            renamableItem.setImagePath(imageName);
        }
        this.helper.skeletonsToRebuild.add(attachment.getActiveSkeleton());
    }

    AttachmentModel moveAttachment(AttachmentModel draggedAttachment, Object target, boolean isBatch) {
        AttachmentModel movedAttachment = draggedAttachment;
        Object originalTarget = target;
        if (target instanceof DrawOrderEntryModel) {
            target = ((DrawOrderEntryModel)target).slotModel;
        }
        EditorModelBase selectionItem = movedAttachment;
        if (target instanceof BoneModel) {
            BoneModel targetBone = (BoneModel)target;
            if (isBatch) {
                SkeletonModel skel = targetBone.skeleton;
                SlotModel newSlot = new SlotModel();
                newSlot.skeleton = skel;
                String slotName = movedAttachment instanceof RenamableItem ? ((RenamableItem)movedAttachment).getResolvedImagePath() : movedAttachment.name;
                newSlot.name = EditorGlobals.uniqueName(slotName, skel.slots, null);
                newSlot.bone = targetBone;
                newSlot.syncRuntimeSlot();
                UndoManager.record(skel.slots);
                UndoManager.record(skel.drawOrder);
                skel.slots.add(newSlot);
                skel.drawOrder.add(newSlot);
                selectionItem = newSlot;
                target = newSlot;
            } else {
                Array<SlotModel> freeSlots = new Array<>();
                for (SlotModel slot : targetBone.skeleton.slots) {
                    if (slot.bone != targetBone) continue;
                    boolean hasSameName = false;
                    for (AttachmentModel existing : targetBone.skeleton.attachments) {
                        if (existing.slot == slot && existing.skinPlaceholder == null && existing.name.equals(movedAttachment.name)) {
                            hasSameName = true;
                            break;
                        }
                    }
                    if (!hasSameName) {
                        freeSlots.add(slot);
                    }
                }
                if (movedAttachment.slot.name.equals("__drag") && freeSlots.isEmpty()) {
                    new SetSlotParentDialog(targetBone, movedAttachment, false).show(EditorGlobals.stage);
                } else if (targetBone == movedAttachment.slot.bone) {
                    new SetSlotParentDialog(targetBone, movedAttachment, false).show(EditorGlobals.stage);
                } else {
                    new SetAttachmentParentDialog(targetBone, movedAttachment, freeSlots).show(EditorGlobals.stage);
                }
                return null;
            }
        }
        SlotModel targetSlot = target instanceof AttachmentModel ? ((AttachmentModel)target).slot : (SlotModel)target;
        Array<MeshAttachmentModel> linkedMeshes = new Array<>();
        // each linked mesh's own skin and name, put back once it has been moved
        Array<SkinModel> linkedSkins = new Array<>();
        Array<String> linkedNames = new Array<>();
        Array<String> linkedPaths = new Array<>();
        SkinPlaceholderModel placeholder = movedAttachment instanceof SkinPlaceholderModel ? (SkinPlaceholderModel)movedAttachment : null;
        if (placeholder != null && placeholder.slot != null) {
            Array<AttachmentModel> skeletonAttachments = placeholder.getActiveSkeleton().attachments;
            for (int j = 0; j < skeletonAttachments.size; ++j) {
                AttachmentModel curAtt = skeletonAttachments.get(j);
                if (curAtt.skinPlaceholder != placeholder || !EditorGlobals.isLinkedMeshAttachment(curAtt)) continue;
                MeshAttachmentModel linkedMesh = (MeshAttachmentModel)curAtt;
                linkedMeshes.add(linkedMesh);
                linkedSkins.add(linkedMesh.skin);
                linkedNames.add(linkedMesh.name);
                linkedPaths.add(linkedMesh.getImagePath());
                this.moveAttachment(linkedMesh.parentMesh, targetSlot, true);
                j = 0;
            }
        }
        MeshAttachmentModel placeholderLinkedMesh = null;
        String linkedName = null;
        String linkedImagePath = null;
        if (targetSlot != movedAttachment.slot && movedAttachment instanceof MeshAttachmentModel) {
            MeshAttachmentModel linkedMesh = (MeshAttachmentModel)movedAttachment;
            if (linkedMesh.isLinkedMesh() && linkedMesh.parentMesh.slot != targetSlot) {
                SkinPlaceholderModel targetPlaceholder = null;
                if (target instanceof SkinPlaceholderModel) {
                    targetPlaceholder = (SkinPlaceholderModel)target;
                } else if (target instanceof AttachmentModel) {
                    targetPlaceholder = ((AttachmentModel)target).skinPlaceholder;
                }
                if (targetPlaceholder != null) {
                    placeholderLinkedMesh = linkedMesh;
                    linkedName = linkedMesh.name;
                    linkedImagePath = linkedMesh.getImagePath();
                    target = targetSlot;
                }
                movedAttachment = linkedMesh.parentMesh;
            }
        }
        SkeletonModel targetSkeleton = targetSlot.skeleton;
        SkeletonModel sourceSkeleton = movedAttachment.slot == null ? targetSkeleton : movedAttachment.getActiveSkeleton();
        if (targetSkeleton == null) {
            throw new IllegalStateException();
        }
        AttachmentModel replacedAttachment = null;
        if (sourceSkeleton != targetSkeleton) {
            AttachmentModel att = AttachmentModel.copyAttachment(movedAttachment, sourceSkeleton);
            att.moveToBone(targetSlot.bone);
            att.transferToSkeleton(targetSkeleton, targetSlot);
            if (att instanceof MeshAttachmentModel) {
                this.copiedMeshes.put((MeshAttachmentModel)movedAttachment, (MeshAttachmentModel)att);
            }
            if (placeholder != null) {
                placeholder = (SkinPlaceholderModel)movedAttachment;
            }
            replacedAttachment = movedAttachment;
            movedAttachment = att;
            selectionItem = att;
        } else if (!targetSkeleton.attachments.contains(movedAttachment, true)) {
            UndoManager.record(targetSkeleton.attachments);
            targetSkeleton.attachments.add(movedAttachment);
            EditorGlobals.recordAndSort(targetSkeleton.attachments);
        }
        UndoManager.record(movedAttachment);
        movedAttachment.removeFromSkinPlaceholder();
        if (target instanceof AttachmentModel) {
            AttachmentModel attachmentModel = (AttachmentModel)target;
            if (attachmentModel.hasSkinPlaceholder()) {
                target = attachmentModel.skinPlaceholder;
                attachmentModel = attachmentModel.skinPlaceholder;
            }
            if (attachmentModel.isSkinPlaceholder()) {
                SkinPlaceholderModel targetPlaceholder = (SkinPlaceholderModel)attachmentModel;
                AttachmentModel attachment = targetPlaceholder.getSkinAttachment();
                if (attachment != null) {
                    if (movedAttachment instanceof MeshAttachmentModel && ((MeshAttachmentModel)movedAttachment).parentMesh == attachment) {
                        this.helper.dropItem(null, attachment, attachment.slot, false);
                        EditorGlobals.ui.showToast(EditorGlobals.localize("The source linked mesh has been moved to the slot."));
                    } else {
                        attachmentModel.getActiveSkeleton().deleteAttachment(attachment, true, true);
                        EditorGlobals.ui.showToast(EditorGlobals.localize("The previous skin placeholder attachment has been deleted."));
                    }
                }
                SkinModel curSkin = targetSlot.skeleton.skin;
                if (curSkin != null) {
                    UndoManager.record(curSkin.attachments);
                    curSkin.attachments.removeValue(movedAttachment, true);
                    curSkin.attachments.add(movedAttachment);
                }
                movedAttachment.skin = curSkin;
                movedAttachment.skinPlaceholder = targetPlaceholder;
                Array<AnimationModel> animations = attachmentModel.getActiveSkeleton().animations;
                int animationCount = animations.size;
                for (int j = 0; j < animationCount; ++j) {
                    Array<TimelineGroupModel> timelineGroups = animations.get(j).timelineGroups;
                    int groupCount = timelineGroups.size;
                    for (int k = 0; k < groupCount; ++k) {
                        TimelineGroupModel tlGroup = timelineGroups.get(k);
                        if (tlGroup.bone != attachmentModel.slot.bone) continue;
                        Array<TimelineModel> timelines = tlGroup.timelines;
                        int timelineCount = timelines.size;
                        for (int timelineIndex = 0; timelineIndex < timelineCount; ++timelineIndex) {
                            TimelineModel timeline = timelines.get(timelineIndex);
                            if (timeline.slot != attachmentModel.slot) continue;
                            Array<AnimationKey> keys = timeline.keys;
                            int keyCount = keys.size;
                            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                                AnimationKey animationKey = keys.get(keyIndex);
                                if (animationKey.attachmentModel != movedAttachment) continue;
                                UndoManager.record(animationKey);
                                animationKey.attachmentModel = attachmentModel;
                            }
                        }
                    }
                }
            }
        } else {
            Array<AttachmentModel> siblings = targetSlot.skeleton.attachments;
            if (movedAttachment.slot == targetSlot) {
                siblings = new Array<>(siblings);
                siblings.removeValue(movedAttachment, true);
            }
            String newName = EditorGlobals.uniqueName(movedAttachment.name, siblings, targetSlot);
            if (!movedAttachment.name.equals(newName)) {
                String oldName = movedAttachment.name;
                movedAttachment.name = newName;
                if (movedAttachment instanceof RenamableItem) {
                    RenamableItem renamableItem = (RenamableItem)movedAttachment;
                    if (renamableItem.getImagePath().isEmpty()) {
                        renamableItem.setImagePath(oldName);
                    }
                }
                EditorGlobals.ui.showToast(EditorGlobals.localize("Attachments have been renamed."));
            }
        }
        if (movedAttachment instanceof RegionAttachmentModel) {
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)movedAttachment;
            if (regionAttachmentModel.name.equals("__drag")) {
                regionAttachmentModel.name = target instanceof SkinPlaceholderModel ? regionAttachmentModel.getResolvedImagePath() : EditorGlobals.uniqueName(regionAttachmentModel.getResolvedImagePath(), targetSlot.skeleton.attachments, targetSlot);
                if (regionAttachmentModel.name != null) {
                    regionAttachmentModel.x = targetSlot.bone.getWorldX() - regionAttachmentModel.slot.bone.getWorldX();
                    regionAttachmentModel.y = targetSlot.bone.getWorldY() - regionAttachmentModel.slot.bone.getWorldY();
                    regionAttachmentModel.imageFileItem.startLoading();
                    EditorGlobals.ui.assetManager.update(500);
                    if (EditorGlobals.ui.assetManager.isLoaded(regionAttachmentModel.imageFileItem.loadedPath)) {
                        regionAttachmentModel.setImageFileItem(regionAttachmentModel.imageFileItem);
                        if ((int)regionAttachmentModel.width % 2 != 0) {
                            regionAttachmentModel.x += 0.5f;
                        }
                        if ((int)regionAttachmentModel.height % 2 != 0) {
                            regionAttachmentModel.y += 0.5f;
                        }
                    }
                }
            }
            if (regionAttachmentModel.name.equals(regionAttachmentModel.getResolvedImagePath())) {
                regionAttachmentModel.setImagePath("");
            }
        }
        if (movedAttachment.slot != targetSlot) {
            movedAttachment.setSlot(targetSlot, true);
            MeshAttachmentModel primaryMesh = movedAttachment instanceof MeshAttachmentModel ? (MeshAttachmentModel)movedAttachment : null;
            if (placeholder != null && placeholder.getSkinAttachment() instanceof MeshAttachmentModel) {
                primaryMesh = (MeshAttachmentModel)placeholder.getSkinAttachment();
            }
            if (primaryMesh != null) {
                for (MeshAttachmentModel mesh : primaryMesh.linkedMeshes) {
                    this.moveAttachment(mesh, targetSlot, true);
                }
                if (primaryMesh.linkedMeshes.notEmpty()) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Linked meshes have also been moved."));
                }
            }
        }
        targetSlot.setCurrentAttachment(movedAttachment, true);
        if (originalTarget instanceof RegionAttachmentModel) {
            RegionAttachmentModel regionAtt = (RegionAttachmentModel)originalTarget;
            Vector2 regionLocalPos = movedAttachment.toLocal(regionAtt.getWorldPosition(EditorGlobals.tempVec2(regionAtt.x, regionAtt.y)));
            movedAttachment.setLocalTransform(regionLocalPos.x, regionLocalPos.y, regionAtt.rotation, regionAtt.scaleX, regionAtt.scaleY);
        } else if (originalTarget instanceof PointAttachmentModel) {
            PointAttachmentModel point = (PointAttachmentModel)originalTarget;
            Vector2 pointLocalPos = movedAttachment.toLocal(point.getWorldPosition(EditorGlobals.tempVec2(point.x, point.y)));
            movedAttachment.setLocalTransform(pointLocalPos.x, pointLocalPos.y, point.rotation, 1.0f, 1.0f);
        } else if (originalTarget instanceof VertexAttachmentModel) {
            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)originalTarget;
            Vector2 vertexLocalPos = movedAttachment.toLocal(vertexAttachmentModel.getCenter(EditorGlobals.tempVec2A));
            movedAttachment.setLocalTransform(vertexLocalPos.x, vertexLocalPos.y, vertexAttachmentModel.getActiveRotation(), vertexAttachmentModel.getScaleX(), vertexAttachmentModel.getScaleY());
        }
        if (replacedAttachment != null) {
            if (replacedAttachment instanceof SkinPlaceholderModel) {
                SkinPlaceholderModel skinPlaceholderModel = (SkinPlaceholderModel)replacedAttachment;
                AttachmentModel attachment = skinPlaceholderModel.getSkinAttachment();
                SkinModel targetSkin = targetSkeleton.skin;
                if (attachment != null && targetSkin != null) {
                    this.moveAttachment(attachment, movedAttachment, true);
                }
            }
            if (replacedAttachment instanceof MeshAttachmentModel) {
                MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)replacedAttachment;
                for (MeshAttachmentModel mesh : meshAttachmentModel.linkedMeshes) {
                    mesh.parentMesh = null;
                    MeshAttachmentModel copiedMesh = (MeshAttachmentModel)AttachmentModel.copyAttachment(mesh, sourceSkeleton);
                    mesh.parentMesh = meshAttachmentModel;
                    copiedMesh.transferToSkeleton(targetSkeleton, targetSlot);
                    copiedMesh.setParentMesh((MeshAttachmentModel)movedAttachment);
                    this.copiedMeshes.put(mesh, copiedMesh);
                    if (mesh == placeholderLinkedMesh) {
                        placeholderLinkedMesh = copiedMesh;
                    }
                    if (mesh != draggedAttachment) continue;
                    selectionItem = copiedMesh;
                }
            }
            sourceSkeleton.deleteAttachment(replacedAttachment, true, false);
            this.treePanel.rebuildSkeletonTree(sourceSkeleton);
            EditorGlobals.editor.updateSkeleton(sourceSkeleton);
        }
        if (placeholderLinkedMesh != null) {
            MeshAttachmentModel relinkedMesh = (MeshAttachmentModel)this.moveAttachment(placeholderLinkedMesh, originalTarget, true);
            relinkedMesh.name = linkedName;
            relinkedMesh.setImagePath(linkedImagePath);
        }
        SkinModel previousSkin = targetSlot.skeleton.skin;
        int linkedCount = linkedMeshes.size;
        for (int j = 0; j < linkedCount; ++j) {
            MeshAttachmentModel linkedMesh = linkedMeshes.get(j);
            MeshAttachmentModel copy = this.copiedMeshes.get(linkedMesh);
            if (copy != null) {
                linkedMesh = copy;
            }
            if (sourceSkeleton == targetSkeleton) {
                targetSlot.skeleton.skin = linkedSkins.get(j);
            }
            if (targetSlot.skeleton.skin == null) {
                linkedMesh.getActiveSkeleton().deleteAttachment(linkedMesh, true, true);
            } else {
                this.moveAttachment(linkedMesh, movedAttachment, true);
            }
            linkedMesh.name = linkedNames.get(j);
            linkedMesh.setImagePath(linkedPaths.get(j));
        }
        targetSlot.skeleton.skin = previousSkin;
        if (this.helper.shouldRestoreSkin) {
            this.helper.skinToRestore.skeleton.skin = this.helper.skinToRestore;
        }
        EditorGlobals.ui.updateToolbar();
        this.treePanel.rebuildSkeletonTree(movedAttachment.getActiveSkeleton());
        EditorGlobals.editor.updateSkeleton(movedAttachment.getActiveSkeleton());
        if (isBatch) {
            ItemTreeNode node = this.treePanel.addSelectedItem(selectionItem);
            if (node != null) {
                node.expandTo();
            }
        } else {
            this.treePanel.selectItem(selectionItem, true);
        }
        this.treePanel.syncSelectionState();
        this.treePanel.refreshTree();
        return movedAttachment;
    }
}
