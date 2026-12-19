package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import java.util.function.Predicate;

/**
 * Cascading deletion, replacement, and draw-order timeline maintenance for {@link SkeletonModel}.
 */
public final class SkeletonDeletionService {
    private SkeletonDeletionService() {
    }

    public static void deleteAttachment(SkeletonModel skeleton, AttachmentModel attachment, boolean deleteLinkedMeshes, boolean warnLinkedMeshes) {
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            if (attachment.isSkinPlaceholder()) {
                SkinPlaceholderModel placeholder = (SkinPlaceholderModel)attachment;
                Array<AttachmentModel> dependents = new Array<>();
                int attachmentCount = skeleton.attachments.size;
                for (int index = 0; index < attachmentCount; ++index) {
                    AttachmentModel dependent = skeleton.attachments.get(index);
                    if (dependent.skinPlaceholder != placeholder) continue;
                    dependents.add(dependent);
                }
                int dependentCount = dependents.size;
                for (int index = 0; index < dependentCount; ++index) {
                    AttachmentModel dependent = dependents.get(index);
                    if (!skeleton.attachments.contains(dependent, true)) continue;
                    deleteAttachment(skeleton, dependent, deleteLinkedMeshes, warnLinkedMeshes);
                }
            }
            UndoManager.record(skeleton.attachments);
            skeleton.attachments.removeValue(attachment, true);
            if (deleteLinkedMeshes && attachment instanceof MeshAttachmentModel) {
                MeshAttachmentModel mesh = (MeshAttachmentModel)attachment;
                if (mesh.isLinkedMesh()) {
                    UndoManager.record(mesh.parentMesh.linkedMeshes);
                    mesh.parentMesh.linkedMeshes.removeValue(mesh, true);
                }
                mesh.deleteLinkedMeshes(warnLinkedMeshes);
            }
            if (attachment.hasSkinPlaceholder() && attachment.skin != null && attachment.skin.skeleton == skeleton) {
                UndoManager.record(attachment.skin.attachments);
                attachment.skin.attachments.removeValue(attachment, true);
            }
            int slotCount = skeleton.slots.size;
            for (int j = 0; j < slotCount; ++j) {
                SlotModel slot = skeleton.slots.get(j);
                if (slot.activeAttachment == attachment) {
                    UndoManager.record(slot);
                    slot.activeAttachment = null;
                }
                if (slot.animateAttachment != attachment) continue;
                UndoManager.record(slot);
                slot.animateAttachment = null;
            }
            removeAttachmentKeys(skeleton, attachment, true);
        }
    }

    public static boolean removeAttachmentKeys(SkeletonModel skeleton, AttachmentModel attachment, boolean removeTargetTimelines) {
        UnstableOrderedSet<TimelineGroupModel> changedGroups = new UnstableOrderedSet<>();
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel timelineGroup : new Array<TimelineGroupModel>(animation.timelineGroups)) {
                for (TimelineModel timelineModel : new Array<>(timelineGroup.timelines)) {
                    boolean removeTimeline = removeTargetTimelines && timelineModel.targetAttachment == attachment;
                    if (!removeTimeline) {
                        for (AnimationKey key : new Array<>(timelineModel.keys)) {
                            if (key.attachmentModel != attachment) continue;
                            timelineModel.removeKeyAtTime(key.time);
                            changedGroups.add(key.timelineGroupModel);
                        }
                    }
                    if (!removeTimeline && !timelineModel.keys.isEmpty()) continue;
                    UndoManager.record(timelineGroup.timelines);
                    timelineGroup.timelines.removeValue(timelineModel, true);
                    changedGroups.add(timelineGroup);
                }
                if (!timelineGroup.timelines.isEmpty()) continue;
                UndoManager.record(animation.timelineGroups);
                UndoManager.record(animation.summaryRebuildAction);
                animation.timelineGroups.removeValue(timelineGroup, true);
            }
        }
        if (changedGroups.notEmpty()) {
            for (TimelineGroupModel changedGroup : changedGroups) {
                changedGroup.refreshTimeline();
            }
            ModelUiBridge.rebuildDopesheetRows();
            return true;
        }
        return false;
    }

    public static void deleteSkin(SkeletonModel skeleton, SkinModel skin) {
        // The bones and constraints of the skin no longer belong to it, as when they are removed from the skin one by one.
        for (BoneModel bone : skin.bones) {
            UndoManager.record(bone.skins);
            bone.skins.removeValue(skin, true);
        }
        for (ConstraintModel constraint : skin.constraints) {
            UndoManager.record(constraint.skins);
            constraint.skins.removeValue(skin, true);
        }
        UndoManager.record(skin.skeleton.skins);
        skin.folder.removeItem(skin);
        skin.skeleton.skins.removeValue(skin, true);
        skin.skeleton.pinnedSkins.removeValue(skin, true);
        if (skeleton.skin == skin) {
            skeleton.setSkinActive(skin, false, true);
        }
        ModelUiBridge.markSkinTreesDirty(skeleton);
    }

    private static void removeFromConstraintOrder(SkeletonModel skeleton, ConstraintModel constraint) {
        for (SkinModel skin : constraint.skins) {
            UndoManager.record(skin.constraints);
            skin.constraints.removeValue(constraint, true);
        }
        UndoManager.record(skeleton.constraints);
        skeleton.constraints.removeValue(constraint, true);
    }

    public static void deleteIkConstraint(SkeletonModel skeleton, IkConstraintModel ikConstraint) {
        removeFromConstraintOrder(skeleton, ikConstraint);
        UndoManager.record(skeleton.ikConstraints);
        skeleton.ikConstraints.removeValue(ikConstraint, true);
        removeIkConstraintTimelines(skeleton, ikConstraint);
    }

    public static boolean removeTimelinesMatching(SkeletonModel skeleton, Predicate<TimelineModel> predicate, boolean rebuildDopesheet) {
        UnstableOrderedSet<TimelineGroupModel> changedGroups = new UnstableOrderedSet<>();
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel timelineGroup : new Array<TimelineGroupModel>(animation.timelineGroups)) {
                for (TimelineModel timelineModel : new Array<>(timelineGroup.timelines)) {
                    if (!predicate.test(timelineModel)) continue;
                    UndoManager.record(timelineGroup.timelines);
                    timelineGroup.timelines.removeValue(timelineModel, true);
                    changedGroups.add(timelineGroup);
                }
                if (!timelineGroup.timelines.isEmpty()) continue;
                UndoManager.record(animation.timelineGroups);
                UndoManager.record(animation.summaryRebuildAction);
                animation.timelineGroups.removeValue(timelineGroup, true);
            }
        }
        if (changedGroups.isEmpty()) {
            return false;
        }
        for (TimelineGroupModel changedGroup : changedGroups) {
            changedGroup.refreshTimeline();
        }
        if (rebuildDopesheet) {
            ModelUiBridge.rebuildDopesheetRows();
        }
        return true;
    }

    public static void removeIkConstraintTimelines(SkeletonModel skeleton, IkConstraintModel ikConstraint) {
        removeTimelinesMatching(skeleton, t -> t.ikConstraint == ikConstraint, true);
    }

    public static void deleteTransformConstraint(SkeletonModel skeleton, TransformConstraintModel transformConstraint) {
        removeFromConstraintOrder(skeleton, transformConstraint);
        UndoManager.record(skeleton.transformConstraints);
        skeleton.transformConstraints.removeValue(transformConstraint, true);
        removeTransformConstraintTimelines(skeleton, transformConstraint);
    }

    public static void removeTransformConstraintTimelines(SkeletonModel skeleton, TransformConstraintModel transformConstraint) {
        removeTimelinesMatching(skeleton, t -> t.transformConstraint == transformConstraint, true);
    }

    public static void deletePathConstraint(SkeletonModel skeleton, PathConstraintModel pathConstraint) {
        removeFromConstraintOrder(skeleton, pathConstraint);
        UndoManager.record(skeleton.pathConstraints);
        if (skeleton.pathConstraints.removeValue(pathConstraint, true)) {
            removePathConstraintTimelines(skeleton, pathConstraint);
        }
    }

    public static void removePathConstraintTimelines(SkeletonModel skeleton, PathConstraintModel pathConstraint) {
        removeTimelinesMatching(skeleton, t -> t.pathConstraint == pathConstraint, true);
    }

    public static void replaceAttachment(SkeletonModel skeleton, AttachmentModel oldAttachment, AttachmentModel newAttachment) {
        UndoManager.record(skeleton.attachments);
        skeleton.attachments.set(skeleton.attachments.indexOf(oldAttachment, true), newAttachment);
        for (SkinModel skin : oldAttachment.getActiveSkeleton().skins) {
            for (int j = skin.attachments.size - 1; j >= 0; --j) {
                AttachmentModel skinAttachment = skin.attachments.get(j);
                if (skinAttachment == oldAttachment) {
                    UndoManager.record(skin.attachments);
                    skin.attachments.set(j, newAttachment);
                    continue;
                }
                if (skinAttachment.skinPlaceholder != oldAttachment) continue;
                UndoManager.record(skinAttachment);
                skinAttachment.skinPlaceholder = (SkinPlaceholderModel)newAttachment;
            }
        }
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel timelineGroup : new Array<TimelineGroupModel>(animation.timelineGroups)) {
                for (TimelineModel timeline : new Array<>(timelineGroup.timelines)) {
                    for (AnimationKey key : new Array<>(timeline.keys)) {
                        if (key.attachmentModel != oldAttachment) continue;
                        UndoManager.record(key);
                        key.attachmentModel = newAttachment;
                    }
                }
            }
        }
        if (oldAttachment.slot.activeAttachment == oldAttachment) {
            UndoManager.record(oldAttachment.slot);
            oldAttachment.slot.activeAttachment = newAttachment;
        }
        if (oldAttachment.slot.animateAttachment == oldAttachment) {
            UndoManager.record(oldAttachment.slot);
            oldAttachment.slot.animateAttachment = newAttachment;
        }
    }

    public static int deleteBone(SkeletonModel skeleton, BoneModel bone, int deletedCount) {
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            UnstableOrderedSet<AnimationModel> affectedAnimations = new UnstableOrderedSet<>();
            int totalDeleted = deleteBoneRecursive(skeleton, bone, deletedCount, affectedAnimations);
            OrderedSetIterator<AnimationModel> animationIterator = affectedAnimations.iterator();
            while (animationIterator.hasNext()) {
                animationIterator.next().rebuildAnimation();
            }
            return totalDeleted;
        }
    }

    public static int deleteBoneRecursive(SkeletonModel skeleton, BoneModel bone, int deletedCount, ObjectSet<AnimationModel> affectedAnimations) {
        ++deletedCount;
        UndoManager.record(skeleton.bones);
        skeleton.bones.removeValue(bone, true);
        int boneCount = skeleton.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            skeleton.bones.get(j).index = j;
        }
        for (SkinModel skin : bone.skins) {
            UndoManager.record(skin.bones);
            skin.bones.removeValue(bone, true);
        }
        for (SlotModel slot : new Array<SlotModel>(skeleton.slots)) {
            if (slot.bone != bone) continue;
            deleteSlot(skeleton, slot, true);
        }
        for (BoneModel child : new Array<>(skeleton.bones)) {
            if (child.parent != bone) continue;
            deletedCount = deleteBoneRecursive(skeleton, child, deletedCount, affectedAnimations);
        }
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel timelineGroup : new Array<TimelineGroupModel>(animation.timelineGroups)) {
                if (timelineGroup.bone != bone) continue;
                UndoManager.record(animation.timelineGroups);
                UndoManager.record(animation.summaryRebuildAction);
                animation.timelineGroups.removeValue(timelineGroup, true);
            }
        }
        for (AttachmentModel attachment : skeleton.attachments) {
            if (!(attachment instanceof VertexAttachmentModel)) continue;
            VertexAttachmentModel vertexAttachment = (VertexAttachmentModel)attachment;
            if (EditorGlobals.isLinkedMeshAttachment(vertexAttachment) || !vertexAttachment.weights.hasBone(bone)) continue;
            if (vertexAttachment.weights.bones.size == 1) {
                vertexAttachment.weights.convertDeformBone(bone, vertexAttachment.slot.bone);
            } else {
                vertexAttachment.weights.removeDeformBone(bone, affectedAnimations);
            }
            vertexAttachment.weights.removeBone(bone);
            if (vertexAttachment.weights.bones.isEmpty()) {
                UndoManager.record(vertexAttachment);
                vertexAttachment.resetWeights();
                vertexAttachment.weights.addBone(vertexAttachment.slot.bone, 1.0f, false);
                vertexAttachment.setDeformEnabled(false);
                continue;
            }
            if (!(vertexAttachment instanceof MeshAttachmentModel)) continue;
            ((MeshAttachmentModel)vertexAttachment).updateTriangleOrder();
        }
        for (IkConstraintModel ikConstraint : new Array<IkConstraintModel>(skeleton.ikConstraints)) {
            int boneIndex = ikConstraint.bones.indexOf(bone, true);
            if (ikConstraint.targetBone == bone || boneIndex != -1 && ikConstraint.bones.size == 1) {
                deleteIkConstraint(skeleton, ikConstraint);
                EditorGlobals.logWarning("Constraint deleted: " + EditorGlobals.describeConstraint(ikConstraint));
                ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints have been deleted."));
                continue;
            }
            if (boneIndex == -1) continue;
            UndoManager.record(ikConstraint.bones);
            ikConstraint.bones.removeIndex(boneIndex);
        }
        for (TransformConstraintModel transformConstraint : new Array<TransformConstraintModel>(skeleton.transformConstraints)) {
            int boneIndex = transformConstraint.bones.indexOf(bone, true);
            if (transformConstraint.targetBone == bone || boneIndex != -1 && transformConstraint.bones.size == 1) {
                deleteTransformConstraint(skeleton, transformConstraint);
                EditorGlobals.logWarning("Constraint deleted: " + EditorGlobals.describeConstraint(transformConstraint));
                ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints have been deleted."));
                continue;
            }
            if (boneIndex == -1) continue;
            UndoManager.record(transformConstraint.bones);
            transformConstraint.bones.removeIndex(boneIndex);
        }
        for (PathConstraintModel pathConstraint : new Array<PathConstraintModel>(skeleton.pathConstraints)) {
            int boneIndex = pathConstraint.bones.indexOf(bone, true);
            if (boneIndex != -1 && pathConstraint.bones.size == 1) {
                deletePathConstraint(skeleton, pathConstraint);
                EditorGlobals.logWarning("Constraint deleted: " + EditorGlobals.describeConstraint(pathConstraint));
                ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints have been deleted."));
                continue;
            }
            if (boneIndex == -1) continue;
            UndoManager.record(pathConstraint.bones);
            pathConstraint.bones.removeIndex(boneIndex);
        }
        ModelUiBridge.rebuildDopesheetRows();
        return deletedCount;
    }

    public static void deleteSlot(SkeletonModel skeleton, SlotModel slot, boolean deleteLinkedMeshes) {
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            Array<SlotModel> previousSlots = new Array<>(skeleton.slots);
            int slotIndex = slot.skeleton.slots.indexOf(slot, true);
            UndoManager.record(skeleton.slots);
            UndoManager.record(skeleton.drawOrder);
            skeleton.slots.removeValue(slot, true);
            skeleton.drawOrder.removeValue(slot, true);
            for (AttachmentModel attachment : new Array<AttachmentModel>(skeleton.attachments)) {
                if (attachment.slot != slot) continue;
                deleteAttachment(skeleton, attachment, deleteLinkedMeshes, false);
            }
            for (PathConstraintModel pathConstraint : new Array<PathConstraintModel>(skeleton.pathConstraints)) {
                if (pathConstraint.targetSlot != slot) continue;
                deletePathConstraint(skeleton, pathConstraint);
            }
            for (AttachmentModel attachment : new Array<>(skeleton.attachments)) {
                if (!(attachment instanceof ClippingAttachmentModel)) continue;
                ClippingAttachmentModel clipping = (ClippingAttachmentModel)attachment;
                if (clipping.endSlot != slot) continue;
                if (slot.skeleton.slots.size == 1) {
                    deleteAttachment(skeleton, clipping, true, false);
                    continue;
                }
                int previousIndex = slotIndex - 1;
                if (previousIndex < 0) {
                    previousIndex = 0;
                }
                UndoManager.record(clipping);
                clipping.endSlot = slot.skeleton.slots.get(previousIndex);
            }
            UnstableOrderedSet<TimelineGroupModel> changedGroups = new UnstableOrderedSet<>();
            for (AnimationModel animation : skeleton.animations) {
                TimelineGroupModel drawOrderGroup = animation.getDrawOrderTimelineGroup();
                if (drawOrderGroup != null) {
                    TimelineModel timelineModel = drawOrderGroup.timelines.first();
                    for (int j = timelineModel.keys.size - 1; j >= 0; --j) {
                        AnimationKey key = timelineModel.keys.get(j);
                        Array<SlotModel> slotOrder = SkeletonSlotLookup.applyOffsets(key.drawOrderOffsets, previousSlots);
                        slotOrder.removeValue(slot, true);
                        for (int k = key.drawOrderOffsets.size - 1; k >= 0; --k) {
                            SkeletonSlotLookup skeletonSlotLookup = key.drawOrderOffsets.get(k);
                            if (skeletonSlotLookup.slotModel != slot) continue;
                            UndoManager.record(key.drawOrderOffsets);
                            key.drawOrderOffsets.removeIndex(k);
                        }
                        Array<SkeletonSlotLookup> newOffsets = SkeletonSlotLookup.computeOffsets(skeleton.slots, slotOrder, new Array<>());
                        if (newOffsets.equals(key.drawOrderOffsets)) continue;
                        UndoManager.record(key.drawOrderOffsets);
                        key.drawOrderOffsets.clear();
                        // Empty offsets are still a key: it sets the setup order.
                        key.drawOrderOffsets.addAll(newOffsets);
                    }
                    if (timelineModel.keys.isEmpty()) {
                        UndoManager.record(animation.timelineGroups);
                        UndoManager.record(animation.summaryRebuildAction);
                        animation.timelineGroups.removeValue(drawOrderGroup, true);
                    }
                }
                for (int groupIndex = animation.timelineGroups.size - 1; groupIndex >= 0; --groupIndex) {
                    TimelineGroupModel timelineGroup = animation.timelineGroups.get(groupIndex);
                    if (timelineGroup.bone != slot.bone) continue;
                    for (int j = timelineGroup.timelines.size - 1; j >= 0; --j) {
                        TimelineModel timelineModel = timelineGroup.timelines.get(j);
                        if (timelineModel.slot != slot) continue;
                        UndoManager.record(timelineGroup.timelines);
                        timelineGroup.timelines.removeIndex(j);
                        changedGroups.add(timelineGroup);
                    }
                    if (!timelineGroup.timelines.isEmpty()) continue;
                    UndoManager.record(animation.timelineGroups);
                    UndoManager.record(animation.summaryRebuildAction);
                    animation.timelineGroups.removeIndex(groupIndex);
                    changedGroups.remove(timelineGroup);
                }
            }
            if (changedGroups.notEmpty()) {
                OrderedSetIterator<TimelineGroupModel> groupIterator = changedGroups.iterator();
                while (groupIterator.hasNext()) {
                    groupIterator.next().refreshTimeline();
                }
                ModelUiBridge.rebuildDopesheetRows();
            }
        }
    }

    public static void updateDrawOrderKeys(SkeletonModel skeleton, Array<SlotModel> previousSlots, Array<SlotModel> movedSlots) {
        UnstableOrderedSet<TimelineGroupModel> removedGroups = new UnstableOrderedSet<>();
        for (AnimationModel animation : skeleton.animations) {
            TimelineGroupModel drawOrderGroup = animation.getDrawOrderTimelineGroup();
            if (drawOrderGroup == null) continue;
            TimelineModel timelineModel = drawOrderGroup.timelines.first();
            for (int j = timelineModel.keys.size - 1; j >= 0; --j) {
                AnimationKey key = timelineModel.keys.get(j);
                movedSlots.sort(new SlotIndexComparator(skeleton));
                Array<DrawOrderSlotPlacement> placements = new Array<>();
                int movedCount = movedSlots.size;
                for (int k = 0; k < movedCount; ++k) {
                    SlotModel movedSlot = movedSlots.get(k);
                    Array<SlotModel> remainingSlots = new Array<>(skeleton.slots);
                    for (SkeletonSlotLookup skeletonSlotLookup : key.drawOrderOffsets) {
                        remainingSlots.removeValue(skeletonSlotLookup.slotModel, true);
                    }
                    for (int laterIndex = k + 1; laterIndex < movedCount; ++laterIndex) {
                        remainingSlots.removeValue(movedSlots.get(laterIndex), true);
                    }
                    DrawOrderSlotPlacement placement = new DrawOrderSlotPlacement();
                    placement.slot = movedSlot;
                    int slotIndex = remainingSlots.indexOf(movedSlot, true);
                    if (slotIndex > 0) {
                        placement.previousSlot = remainingSlots.get(slotIndex - 1);
                    } else {
                        if (slotIndex != 0 || remainingSlots.size <= 1) continue;
                        placement.nextSlot = remainingSlots.get(1);
                    }
                    placements.add(placement);
                }
                Array<SlotModel> slotOrder = SkeletonSlotLookup.applyOffsets(key.drawOrderOffsets, previousSlots);
                for (DrawOrderSlotPlacement placement : placements) {
                    slotOrder.removeValue(placement.slot, true);
                }
                for (DrawOrderSlotPlacement placement : placements) {
                    if (placement.previousSlot != null) {
                        slotOrder.insert(slotOrder.indexOf(placement.previousSlot, true) + 1, placement.slot);
                        continue;
                    }
                    slotOrder.insert(slotOrder.indexOf(placement.nextSlot, true), placement.slot);
                }
                Array<SkeletonSlotLookup> newOffsets = SkeletonSlotLookup.computeOffsets(skeleton.slots, slotOrder, new Array<>());
                SkeletonSlotLookup.applyOffsets(newOffsets, skeleton.slots);
                if (newOffsets.equals(key.drawOrderOffsets)) continue;
                UndoManager.record(key.drawOrderOffsets);
                key.drawOrderOffsets.clear();
                // Empty offsets are still a key: it sets the setup order.
                key.drawOrderOffsets.addAll(newOffsets);
            }
            if (!timelineModel.keys.isEmpty()) continue;
            UndoManager.record(animation.timelineGroups);
            UndoManager.record(animation.summaryRebuildAction);
            animation.timelineGroups.removeValue(drawOrderGroup, true);
            removedGroups.add(drawOrderGroup);
        }
        if (removedGroups.notEmpty()) {
            ModelUiBridge.rebuildDopesheetRows();
        }
    }
}
