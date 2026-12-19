package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.Queue;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.Comparator;

/**
 * Executes bone, slot, and skeleton reparenting and cross-skeleton transfers initiated from tree drag-and-drop or dialogs.
 */
final class TreeReparentExecutor {
    private final TreeHierarchyEditHelper helper;
    private final TreePanel treePanel;
    private final Array<SkeletonSlotMove> slotMoves = new Array<>();
    private final ObjectMap<BoneModel, BoneModel> copiedBones = new ObjectMap<>();

    TreeReparentExecutor(TreeHierarchyEditHelper helper, TreePanel treePanel) {
        this.helper = helper;
        this.treePanel = treePanel;
    }

    void flushSlotMoves() {
        if (this.slotMoves.notEmpty()) {
            for (SkeletonSlotMove slotMove : this.slotMoves) {
                Array<SlotModel> list = slotMove.slots;
                IntArray slotIndices = slotMove.slotIndices;
                int count = list.size;
                for (int j = 0; j < count; ++j) {
                    list.get(j).slotData.setIndex(slotIndices.get(j));
                }
                list.sort(new Comparator<SlotModel>() {
                    @Override
                    public int compare(SlotModel first, SlotModel second) {
                        return first.slotData.index - second.slotData.index;
                    }
                });
                SkeletonModel skeleton = slotMove.skeletonModel;
                skeleton.slots.truncate(skeleton.slots.size - list.size);
                skeleton.drawOrder.truncate(skeleton.drawOrder.size - list.size);
                skeleton.slots.addAll(list);
                skeleton.drawOrder.addAll(list);
            }
            this.slotMoves.clear();
            this.treePanel.rebuildAllTrees(true);
            this.helper.skeletonsToRebuild.clear(4);
        }
    }

    void clearBatchState() {
        this.copiedBones.clear(16);
    }

    void moveBone(ItemTreeNode draggedNode, BoneModel bone, BoneModel newParent) {
        BoneModel copiedBone = this.copiedBones.get(bone);
        if (copiedBone != null) {
            bone = copiedBone;
        }
        if (bone.parent == newParent) {
            return;
        }
        SkeletonModel skel = bone.skeleton;
        SkeletonModel targetSkeleton = newParent.skeleton;
        if (skel == targetSkeleton) {
            if (bone.isAncestorOf(newParent)) {
                for (int j = 0; j < bone.skeleton.bones.size; ++j) {
                    BoneModel child = bone.skeleton.bones.get(j);
                    if (child.parent != bone) continue;
                    UndoManager.record(child);
                    child.changeParent(bone.parent);
                    j = 0;
                }
            }
            UndoManager.record(bone);
            bone.changeParent(newParent);
            this.treePanel.rebuildSkeletonTree(skel, true, true);
        } else {
            Queue<BoneModel> copyQueue = new Queue<>();
            BoneModel boneCopy = this.copyBoneToSkeleton(bone, newParent, copyQueue);
            SkeletonSlotMove slotMove = null;
            int count = this.slotMoves.size;
            for (int j = 0; j < count; ++j) {
                if (this.slotMoves.get(j).skeletonModel == targetSkeleton) {
                    slotMove = this.slotMoves.get(j);
                    break;
                }
            }
            if (slotMove == null) {
                slotMove = new SkeletonSlotMove(targetSkeleton);
                this.slotMoves.add(slotMove);
            }
            this.collectSlotIndices(bone, slotMove);
            this.moveSlotsToCopies(bone, copyQueue, slotMove);
            UndoManager.commitGroup();
            this.treePanel.rebuildSkeletonTree(skel, true, true);
            EditorGlobals.actions.clearSelection();
            bone = boneCopy;
        }
        ItemTreeNode boneNode = this.helper.selectionHistory.findNode(bone);
        if (boneNode != null) {
            boneNode.expandTo();
            if (draggedNode != null) {
                this.treePanel.selectNode(boneNode, true);
                this.treePanel.refreshTree();
                boneNode.setExpanded(draggedNode.isExpanded());
            }
        }
    }

    private BoneModel copyBoneToSkeleton(BoneModel bone, BoneModel newParent, Queue<BoneModel> copyQueue) {
        SkeletonModel sourceSkeleton = bone.skeleton;
        SkeletonModel targetSkeleton = newParent.skeleton;
        BoneModel boneCopy = new BoneModel(bone, targetSkeleton, newParent);
        boneCopy.name = EditorGlobals.uniqueName(boneCopy.name, targetSkeleton.bones, null);
        copyQueue.addLast(boneCopy);
        this.copiedBones.put(bone, boneCopy);
        Vector2 vec = Editor.worldToLocal(newParent, new Vector2(bone.getWorldX(), bone.getWorldY()));
        boneCopy.setupX = vec.x;
        boneCopy.setupY = vec.y;
        float rotationDelta = newParent.getWorldRotationX() - bone.parent.getWorldRotationX();
        boneCopy.setupRotation = EditorGlobals.normalizeAngle(boneCopy.setupRotation - rotationDelta);
        UndoManager.record(targetSkeleton.bones);
        targetSkeleton.addBone(boneCopy);
        boneCopy.updateRuntimeBones();
        Array<BoneModel> bones = new Array<>(sourceSkeleton.bones);
        int count = bones.size;
        for (int j = 0; j < count; ++j) {
            BoneModel boneModel = bones.get(j);
            if (boneModel.parent != bone) continue;
            this.copyBoneToSkeleton(boneModel, boneCopy, copyQueue);
        }
        return boneCopy;
    }

    private void collectSlotIndices(BoneModel bone, SkeletonSlotMove slotMove) {
        SkeletonModel skeleton = bone.skeleton;
        Array<SlotModel> slots = new Array<>(skeleton.slots);
        int slotCount = slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slot = slots.get(j);
            if (slot.bone != bone) continue;
            slotMove.slotIndices.add(j);
        }
        Array<BoneModel> bones = new Array<>(skeleton.bones);
        int boneCount = bones.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel child = bones.get(j);
            if (child.parent != bone) continue;
            this.collectSlotIndices(child, slotMove);
        }
    }

    private void moveSlotsToCopies(BoneModel bone, Queue<BoneModel> copyQueue, SkeletonSlotMove slotMove) {
        SkeletonModel skeleton = bone.skeleton;
        BoneModel boneCopy = copyQueue.removeFirst();
        Array<SlotModel> slots = new Array<>(skeleton.slots);
        int slotCount = slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slot = slots.get(j);
            if (slot.bone != bone) continue;
            slotMove.slots.add(this.moveSlot(null, slot, boneCopy, false));
        }
        Array<BoneModel> bones = new Array<>(skeleton.bones);
        int boneCount = bones.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel child = bones.get(j);
            if (child.parent != bone) continue;
            this.moveSlotsToCopies(child, copyQueue, slotMove);
        }
        skeleton.deleteBone(bone, 0);
    }

    void moveSkeleton(SkeletonModel draggedSkeleton, SkeletonModel targetSkeleton) {
        if (draggedSkeleton == targetSkeleton) {
            return;
        }
        UndoManager.record(EditorGlobals.editor.project.skeletons);
        EditorGlobals.editor.project.skeletons.removeValue(draggedSkeleton, true);
        int insertIndex = this.helper.topTargetNode == null ? EditorGlobals.editor.project.skeletons.indexOf(targetSkeleton, true) + 1 : 0;
        EditorGlobals.editor.project.skeletons.insert(insertIndex, draggedSkeleton);
        this.treePanel.rebuildAllTrees(true);
    }

    SlotModel moveSlot(ItemTreeNode draggedNode, SlotModel slot, BoneModel newParent, boolean rebuildTree) {
        SkeletonModel sourceSkeleton = slot.skeleton;
        SkeletonModel targetSkeleton = newParent.skeleton;
        SlotModel movedSlot = slot;
        if (sourceSkeleton == targetSkeleton) {
            slot.changeBone(newParent);
            if (rebuildTree) {
                this.treePanel.rebuildSkeletonTree(sourceSkeleton, true, true);
            }
        } else {
            SlotModel curSlot = EditorGlobals.projectActions.duplicateSlot(slot, slot.bone, false, null);
            curSlot.name = slot.name;
            int attachmentCount = sourceSkeleton.attachments.size;
            for (int j = 0; j < attachmentCount; ++j) {
                AttachmentModel attachment = sourceSkeleton.attachments.get(j);
                if (attachment.slot != curSlot || attachment.hasSkinPlaceholder()) continue;
                attachment.moveToBone(newParent);
            }
            UndoManager.record(curSlot);
            curSlot.skeleton = targetSkeleton;
            curSlot.bone = newParent;
            curSlot.name = EditorGlobals.uniqueName(curSlot.name, targetSkeleton.slots, null);
            UndoManager.record(targetSkeleton.slots);
            UndoManager.record(targetSkeleton.drawOrder);
            targetSkeleton.slots.add(curSlot);
            targetSkeleton.drawOrder.add(curSlot);
            curSlot.syncRuntimeSlot();
            SkinModel sourceSkin = sourceSkeleton.skin;
            SkinModel targetSkin = targetSkeleton.skin;
            int count = sourceSkeleton.attachments.size;
            for (int j = 0; j < count; ++j) {
                AttachmentModel attachment = sourceSkeleton.attachments.get(j);
                if (attachment.slot != curSlot || attachment.hasSkinPlaceholder()) continue;
                if (sourceSkin != null && targetSkin != null && attachment.isSkinPlaceholder()) {
                    SkinPlaceholderModel placeholder = (SkinPlaceholderModel)attachment;
                    AttachmentModel skinAttachment = null;
                    int skinAttachmentCount = sourceSkin.attachments.size;
                    for (int k = 0; k < skinAttachmentCount; ++k) {
                        AttachmentModel candidate = sourceSkin.attachments.get(k);
                        if (candidate.skinPlaceholder != placeholder) continue;
                        skinAttachment = candidate;
                    }
                    if (skinAttachment != null) {
                        if (EditorGlobals.isLinkedMeshAttachment(skinAttachment)) {
                            ((MeshAttachmentModel)skinAttachment).parentMesh.transferToSkeleton(targetSkeleton, curSlot);
                        }
                        skinAttachment.transferToSkeleton(targetSkeleton, curSlot);
                        skinAttachment.skin = targetSkin;
                        skinAttachment.skinPlaceholder = placeholder;
                        targetSkin.attachments.add(skinAttachment);
                    }
                }
                attachment.transferToSkeleton(targetSkeleton, curSlot);
            }
            sourceSkeleton.deleteSlot(curSlot, false);
            sourceSkeleton.deleteSlot(slot, true);
            movedSlot = curSlot;
            if (rebuildTree) {
                this.treePanel.rebuildSkeletonTree(sourceSkeleton, true, true);
                this.treePanel.rebuildSkeletonTree(targetSkeleton, true, true);
            }
        }
        if (rebuildTree) {
            EditorGlobals.ui.updateToolbar();
            ItemTreeNode itemTreeNode = this.helper.selectionHistory.findNode(movedSlot);
            if (itemTreeNode != null) {
                itemTreeNode.expandTo();
                if (draggedNode != null) {
                    itemTreeNode.setExpanded(draggedNode.isExpanded());
                }
            }
        }
        return movedSlot;
    }
}
