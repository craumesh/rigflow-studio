package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

/**
 * Post-load normalization and validation repairs for a {@link SkeletonModel}.
 */
public final class SkeletonNormalizer {
    private SkeletonNormalizer() {
    }

    public static void normalizeLoaded(SkeletonModel skeleton) {
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            skeleton.animationsRoot.treeNodeModel = skeleton.animationsNode;
            skeleton.skinsRoot.treeNodeModel = skeleton.skinsNode;
            skeleton.eventsRoot.treeNodeModel = skeleton.eventsNode;
            skeleton.pinnedSkinsRoot.items = skeleton.pinnedSkins;
            if (skeleton.skin != null && !skeleton.skins.contains(skeleton.skin, true)) {
                skeleton.skin = null;
            }
            UnstableOrderedSet<AnimationModel> affectedAnimations = new UnstableOrderedSet<>();
            for (int j = skeleton.bones.size - 1; j >= 0; --j) {
                BoneModel bone = skeleton.bones.get(j);
                if (bone.skeleton != skeleton) {
                    ProjectIO.removeWithWarning(bone, "Removed bone (invalid skeleton): " + EditorGlobals.describeBone(bone));
                    SkeletonDeletionService.deleteBoneRecursive(skeleton, bone, 0, affectedAnimations);
                    continue;
                }
                if (bone.parent == null || bone.parent.skeleton == skeleton) continue;
                ProjectIO.removeWithWarning(bone, "Removed bone (parent has invalid skeleton): " + EditorGlobals.describeBone(bone));
                SkeletonDeletionService.deleteBoneRecursive(skeleton, bone, 0, affectedAnimations);
            }
            OrderedSetIterator<AnimationModel> animationIterator = affectedAnimations.iterator();
            while (animationIterator.hasNext()) {
                animationIterator.next().rebuildAnimation();
            }
            UnstableOrderedSet<TreeFolderModel> folders = new UnstableOrderedSet<>();
            int eventCount = skeleton.events.size;
            for (int j = 0; j < eventCount; ++j) {
                folders.add(skeleton.events.get(j).folder);
            }
            int skinCount = skeleton.skins.size;
            for (int j = 0; j < skinCount; ++j) {
                folders.add(skeleton.skins.get(j).folder);
            }
            for (int index = skeleton.animations.size - 1; index >= 0; --index) {
                AnimationModel animation = skeleton.animations.get(index);
                animation.folder.recoverIntoRoot(skeleton.animationsRoot, "animation");
                folders.add(animation.folder);
                boolean hasEventTimelines = false;
                for (int i = animation.timelineGroups.size - 1; i >= 0; --i) {
                    TimelineGroupModel group = animation.timelineGroups.get(i);
                    if (!group.isTimelineType(EventTimeline.class)) continue;
                    for (int j = group.timelines.size - 1; j >= 0; --j) {
                        TimelineModel timelineModel = group.timelines.get(j);
                        if (skeleton.events.contains(timelineModel.event, true)) continue;
                        ProjectIO.removeWithWarning(timelineModel, "Removed event timeline (no event data): " + EditorGlobals.describeTimeline(timelineModel));
                        group.timelines.removeIndex(j);
                    }
                    if (group.timelines.isEmpty()) {
                        animation.timelineGroups.removeIndex(i);
                    } else {
                        group.rebuildSummaryKeys();
                    }
                    hasEventTimelines = true;
                }
                if (!hasEventTimelines) continue;
                animation.summaryGroup.rebuildAllSummaryKeys();
            }
            OrderedSetIterator<TreeFolderModel> folderIterator = folders.iterator();
            while (folderIterator.hasNext()) {
                TreeFolderModel folder = folderIterator.next();
                if (folder.treeFolderModel == null || folder.treeFolderModel.subfolders.contains(folder, true)) continue;
                ProjectIO.removeWithWarning(folder, "Removed orphaned folder: " + EditorGlobals.describeFolder(folder));
                folder.delete();
            }
            boolean wasUndoDisabled = UndoManager.isDisabled();
            UndoManager.setDisabled(true);
            try {
                AttachmentModel.removeDuplicateAttachments(skeleton);
                Array<AttachmentModel> attachmentsCopy = new Array<>(skeleton.attachments);
                Object[] attachmentItems = attachmentsCopy.items;
                for (int i = attachmentsCopy.size - 1; i >= 0; --i) {
                    AttachmentModel attachment = (AttachmentModel)attachmentItems[i];
                    if (attachment instanceof VertexAttachmentModel) {
                        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachment;
                        int minVertices = attachment instanceof PathAttachmentModel ? 12 : 6;
                        if (vertexAttachmentModel.vertices.size < minVertices) {
                            ProjectIO.removeWithWarning(attachment, "Removed attachment (too few vertices): " + EditorGlobals.describeAttachment(attachment));
                            SkeletonDeletionService.deleteAttachment(skeleton, attachment, true, false);
                            continue;
                        }
                    }
                    if (attachment.getActiveSkeleton() != skeleton) {
                        ProjectIO.removeWithWarning(attachment, "Removed attachment (wrong skeleton): " + EditorGlobals.describeAttachment(attachment));
                        SkeletonDeletionService.deleteAttachment(skeleton, attachment, true, false);
                        continue;
                    }
                    if (attachment instanceof ClippingAttachmentModel) {
                        ClippingAttachmentModel clipping = (ClippingAttachmentModel)attachment;
                        if (clipping.endSlot.skeleton != skeleton) {
                            ProjectIO.addWarning("Fixed clipping attachment end slot (wrong skeleton): " + EditorGlobals.describeAttachment(clipping));
                            clipping.endSlot = skeleton.findSlot(clipping.endSlot.name);
                            if (clipping.endSlot == null) {
                                clipping.endSlot = skeleton.slots.first();
                            }
                        }
                    }
                    if (!attachment.hasSkinPlaceholder()) continue;
                    boolean isInSkin = false;
                    if (attachment.skin != null) {
                        if (!skeleton.skins.contains(attachment.skin, true)) {
                            ProjectIO.removeWithWarning(attachment, "Removed skin attachment (invalid skin): " + EditorGlobals.describeAttachment(attachment));
                            SkeletonDeletionService.deleteAttachment(skeleton, attachment, true, false);
                            continue;
                        }
                        if (attachment.skin.attachments.contains(attachment, true)) {
                            isInSkin = true;
                        }
                    } else {
                        for (int j = 0; j < skeleton.skins.size; ++j) {
                            SkinModel skinModel = skeleton.skins.get(j);
                            if (skinModel.attachments.contains(attachment, true)) {
                                attachment.skin = skinModel;
                                isInSkin = true;
                                break;
                            }
                        }
                    }
                    if (isInSkin) continue;
                    ProjectIO.removeWithWarning(attachment, "Removed skin attachment (not found in a skin): " + EditorGlobals.describeAttachment(attachment));
                    SkeletonDeletionService.deleteAttachment(skeleton, attachment, true, false);
                }
                for (int i = skeleton.skins.size - 1; i >= 0; --i) {
                    SkinModel skin = skeleton.skins.get(i);
                    if (skin.skeleton != skeleton) {
                        ProjectIO.removeWithWarning(skin, "Removed skin (wrong skeleton): " + EditorGlobals.describeSkin(skin));
                        skeleton.skins.removeIndex(i);
                        SkeletonDeletionService.deleteSkin(skeleton, skin);
                        continue;
                    }
                    for (int j = skin.attachments.size - 1; j >= 0; --j) {
                        AttachmentModel attachment = skin.attachments.get(j);
                        if (attachment.skin == null) {
                            ProjectIO.removeWithWarning(attachment, "Removed attachment from skin: " + EditorGlobals.describeSkin(skin) + ", " + EditorGlobals.describeAttachment(attachment));
                            skin.attachments.removeIndex(j);
                            continue;
                        }
                        if (attachment.skin != skin) {
                            ProjectIO.removeWithWarning(attachment, "Removed skin attachment (wrong skin): " + EditorGlobals.describeSkin(skin) + ", " + EditorGlobals.describeAttachment(attachment));
                            skin.attachments.removeIndex(j);
                            SkeletonDeletionService.deleteAttachment(skeleton, attachment, true, false);
                            continue;
                        }
                        if (attachment.getActiveSkeleton() == skeleton) continue;
                        ProjectIO.removeWithWarning(attachment, "Removed skin attachment (invalid slot): " + EditorGlobals.describeAttachment(attachment));
                        skin.attachments.removeIndex(j);
                        SkeletonDeletionService.deleteAttachment(skeleton, attachment, true, false);
                    }
                }
                for (int i = skeleton.ikConstraints.size - 1; i >= 0; --i) {
                    IkConstraintModel ikConstraint = skeleton.ikConstraints.get(i);
                    for (BoneModel bone : ikConstraint.bones) {
                        if (!skeleton.bones.contains(bone, true)) {
                            ProjectIO.removeWithWarning(ikConstraint, "Removed IK constraint (missing bone): " + EditorGlobals.describeConstraint(ikConstraint));
                            skeleton.ikConstraints.removeIndex(i);
                            SkeletonDeletionService.removeIkConstraintTimelines(skeleton, ikConstraint);
                            break;
                        }
                    }
                }
                if (skeleton.slots.isEmpty() && skeleton.legacySkins != null) {
                    skeleton.slots.addAll(skeleton.legacySkins);
                }
                skeleton.legacySkins = null;
                UnstableOrderedMap<String, SlotModel> slotsByName = new UnstableOrderedMap<>();
                int slotCount = skeleton.slots.size;
                for (int i = 0; i < slotCount; ++i) {
                    SlotModel slot = skeleton.slots.get(i);
                    SlotModel duplicateSlot = slotsByName.put(slot.name, slot);
                    if (duplicateSlot == null) continue;
                    String uniqueName = EditorGlobals.uniqueName(duplicateSlot.name, skeleton.slots, duplicateSlot);
                    ProjectIO.addWarning("Slot renamed (name conflict): " + EditorGlobals.describeSlot(duplicateSlot) + " -> " + uniqueName);
                    duplicateSlot.name = uniqueName;
                }
                skeleton.drawOrder.clear();
                skeleton.drawOrder.addAll(skeleton.slots);
                for (int i = skeleton.slots.size - 1; i >= 0; --i) {
                    SlotModel slot = skeleton.slots.get(i);
                    if (skeleton.bones.contains(slot.bone, true)) continue;
                    ProjectIO.removeWithWarning(slot, "Removed slot (invalid bone): " + EditorGlobals.describeSlot(slot));
                    SkeletonDeletionService.deleteSlot(skeleton, slot, true);
                }
                for (int i = skeleton.ikConstraints.size - 1; i >= 0; --i) {
                    IkConstraintModel ikConstraint = skeleton.ikConstraints.get(i);
                    if (ikConstraint.bones.size == 1 || ikConstraint.bones.peek().parent == ikConstraint.bones.first()) continue;
                    ProjectIO.removeWithWarning(ikConstraint, "Removed IK constraint (bones between parent and child is no longer supported): " + ikConstraint.name);
                    SkeletonDeletionService.deleteIkConstraint(skeleton, ikConstraint);
                }
                for (EventModel event : skeleton.events) {
                    event.folder.recoverIntoRoot(skeleton.eventsRoot, "event");
                }
                for (SkinModel skin : skeleton.skins) {
                    skin.folder.recoverIntoRoot(skeleton.skinsRoot, "skin");
                }
            }
            finally {
                UndoManager.setDisabled(wasUndoDisabled);
            }
        }
    }

    public static void validateLoaded(SkeletonModel skeleton) {
        if (skeleton.constraints.isEmpty()) {
            ConstraintOrderSolver.computeConstraintOrder(skeleton, skeleton.constraints);
        }
        // Projects saved before deleting a skin removed it from its bones and constraints still list it there.
        for (BoneModel bone : skeleton.bones) {
            for (int j = bone.skins.size - 1; j >= 0; --j) {
                SkinModel skin = bone.skins.get(j);
                if (skeleton.skins.contains(skin, true)) continue;
                ProjectIO.addWarning("Deleted skin removed from bone: " + EditorGlobals.describeBone(bone) + ", " + skin.name);
                bone.skins.removeIndex(j);
            }
        }
        for (ConstraintModel constraint : skeleton.constraints) {
            for (int j = constraint.skins.size - 1; j >= 0; --j) {
                SkinModel skin = constraint.skins.get(j);
                if (skeleton.skins.contains(skin, true)) continue;
                ProjectIO.addWarning("Deleted skin removed from constraint: " + EditorGlobals.describeConstraint(constraint) + ", " + skin.name);
                constraint.skins.removeIndex(j);
            }
        }
    }
}
