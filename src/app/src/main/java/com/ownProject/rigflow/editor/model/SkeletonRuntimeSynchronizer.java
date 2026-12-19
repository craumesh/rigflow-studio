package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.AudioManager;
import com.ownProject.rigflow.editor.audio.AudioSourcePair;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skin;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintSolver;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;

/**
 * Synchronizes editor {@link SkeletonModel} state with runtime/preview skeletons, resource loaders, and audio sources.
 */
public final class SkeletonRuntimeSynchronizer {
    private SkeletonRuntimeSynchronizer() {
    }

    public static void unloadResources(SkeletonModel skeleton) {
        if (!EditorGlobals.editor.headlessFlag) {
            skeleton.imagesNode.unload();
            skeleton.audioNode.unload();
        }
        unloadFileItems(skeleton);
    }

    public static void unloadFileItems(SkeletonModel skeleton) {
        synchronized (skeleton.loadedImages) {
            if (skeleton.loadedImages.notEmpty()) {
                skeleton.unloadingImages = true;
                for (FileBrowserItem image : skeleton.loadedImages) {
                    image.unload();
                }
                skeleton.unloadingImages = false;
                skeleton.loadedImages.clear();
            }
        }
        synchronized (skeleton.loadedAudio) {
            if (skeleton.loadedAudio.notEmpty()) {
                for (FileBrowserItem audio : skeleton.loadedAudio) {
                    audio.unload();
                }
                skeleton.loadedAudio.clear();
            }
        }
        if (skeleton.imagesNode != null && skeleton.imagesNode.fileHandle != null) {
            skeleton.imagesNode.unload();
        }
        if (skeleton.audioNode != null && skeleton.audioNode.fileHandle != null) {
            skeleton.audioNode.unload();
        }
    }

    public static void setToSetupPose(SkeletonModel skeleton) {
        for (BoneModel bone : skeleton.bones) {
            bone.animateX = bone.setupX;
            bone.animateY = bone.setupY;
            bone.animateRotation = bone.setupRotation;
            bone.animateScaleX = bone.setupScaleX;
            bone.animateScaleY = bone.setupScaleY;
        }
        for (IkConstraintModel ikConstraint : skeleton.ikConstraints) {
            ikConstraint.animateBendDirection = ikConstraint.setupBendDirection;
            ikConstraint.animateStretch = ikConstraint.setupStretch;
            ikConstraint.animateCompress = ikConstraint.setupCompress;
            ikConstraint.animateMix = ikConstraint.setupMix;
            ikConstraint.animateSoftness = ikConstraint.setupSoftness;
        }
        for (TransformConstraintModel transformConstraint : skeleton.transformConstraints) {
            transformConstraint.animateRotateMix = transformConstraint.setupRotateMix;
            transformConstraint.animateTranslateMix = transformConstraint.setupTranslateMix;
            transformConstraint.animateScaleMix = transformConstraint.setupScaleMix;
            transformConstraint.animateShearMix = transformConstraint.setupShearMix;
        }
        for (PathConstraintModel pathConstraint : skeleton.pathConstraints) {
            pathConstraint.animatePosition = pathConstraint.setupPosition;
            pathConstraint.animateSpacing = pathConstraint.setupSpacing;
            pathConstraint.animateRotateMix = pathConstraint.setupRotateMix;
            pathConstraint.animateTranslateMix = pathConstraint.setupTranslateMix;
        }
        skeleton.drawOrder.clear();
        skeleton.drawOrder.addAll(skeleton.slots);
        for (SlotModel slot : skeleton.drawOrder) {
            slot.syncModelPass();
        }
        for (AttachmentModel attachment : skeleton.attachments) {
            attachment.resetToSetupPose();
        }
    }

    public static void sortBones(SkeletonModel skeleton) {
        ModelComparator.sortBonesParentFirst(skeleton.bones);
        int boneCount = skeleton.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            skeleton.bones.get(j).index = j;
        }
        for (BoneModel bone : skeleton.bones) {
            bone.updateRuntimeBones();
        }
    }

    public static void updateWorldTransform(SkeletonModel skeleton) {
        updateRuntimeSkeleton(skeleton, true, true);
    }

    public static void updateRuntimeSkeleton(SkeletonModel skeleton, boolean updateAllAttachments, boolean resortBones) {
        EditorGlobals.assertMainThread();
        Array<Bone> runtimeBones = skeleton.runtimeSkeleton.bones;
        Array<Slot> runtimeSlots = skeleton.runtimeSkeleton.slots;
        Array<Bone> previewBones = skeleton.previewSkeleton.bones;
        Array<Slot> previewSlots = skeleton.previewSkeleton.slots;
        runtimeBones.clear();
        runtimeSlots.clear();
        skeleton.runtimeDrawOrder.clear();
        skeleton.runtimeSkeleton.setDrawOrder(skeleton.runtimeDrawOrder);
        skeleton.runtimeSkeleton.ikConstraints.clear();
        skeleton.runtimeSkeleton.transformConstraints.clear();
        skeleton.runtimeSkeleton.pathConstraints.clear();
        skeleton.runtimeSkeleton.physicsConstraints.clear();
        previewBones.clear();
        previewSlots.clear();
        skeleton.previewDrawOrder.clear();
        skeleton.previewSkeleton.setDrawOrder(skeleton.previewDrawOrder);
        skeleton.previewSkeleton.ikConstraints.clear();
        skeleton.previewSkeleton.transformConstraints.clear();
        skeleton.previewSkeleton.pathConstraints.clear();
        skeleton.previewSkeleton.physicsConstraints.clear();
        skeleton.skeletonData.bones.clear();
        skeleton.skeletonData.slots.clear();
        skeleton.skeletonData.skins.clear();
        skeleton.skeletonData.defaultSkin = skeleton.defaultSkin;
        skeleton.skeletonData.events.clear();
        skeleton.skeletonData.animations.clear();
        skeleton.skeletonData.ikConstraints.clear();
        skeleton.skeletonData.transformConstraints.clear();
        skeleton.skeletonData.pathConstraints.clear();
        skeleton.skeletonData.physicsConstraints.clear();
        if (skeleton.drawOrder.size != skeleton.slots.size) {
            skeleton.drawOrder.clear();
            skeleton.drawOrder.addAll(skeleton.slots);
        }
        int boneCount = skeleton.bones.size;
        if (skeleton.bones.isEmpty()) {
            throw new RuntimeException("Skeleton has no bones: " + skeleton.name);
        }
        if (skeleton.bones.first().parent != null) {
            throw new RuntimeException("First bone must be the root: " + EditorGlobals.describeBone(skeleton.bones.first()));
        }
        if (resortBones) {
            ModelComparator.sortBonesParentFirst(skeleton.bones);
        }
        Object[] boneItems = skeleton.bones.items;
        for (int index = 1; index < boneCount; ++index) {
            BoneModel bone = (BoneModel)boneItems[index];
            if (bone.skins.notEmpty()) {
                bone.skinDependent = true;
                BoneModel ancestor = bone;
                do {
                    ancestor.leadsToSkinBone = true;
                    ancestor = ancestor.parent;
                } while (ancestor != null && !ancestor.leadsToSkinBone);
                continue;
            }
            bone.skinDependent = bone.parent.skinDependent;
            bone.leadsToSkinBone = false;
        }
        for (int index = 0; index < boneCount; ++index) {
            BoneModel bone = (BoneModel)boneItems[index];
            bone.active = !bone.skinDependent;
        }
        for (int index = skeleton.pinnedSkins.size - 1; index >= 0; --index) {
            activateSkinBones((SkinModel)skeleton.pinnedSkins.get(index));
        }
        if (skeleton.skin != null) {
            activateSkinBones(skeleton.skin);
        }
        if (EditorGlobals.prefs != null && EditorGlobals.prefs.treeHideSkinBones) {
            for (int index = 0; index < boneCount; ++index) {
                BoneModel bone = (BoneModel)boneItems[index];
                bone.visibleInTree = bone.active;
            }
        } else {
            for (int index = 0; index < boneCount; ++index) {
                ((BoneModel)boneItems[index]).visibleInTree = true;
            }
        }
        if (EditorGlobals.prefs == null || !EditorGlobals.prefs.hideSkinBones) {
            for (int index = 0; index < boneCount; ++index) {
                ((BoneModel)boneItems[index]).active = true;
            }
        }
        for (int index = 0; index < boneCount; ++index) {
            BoneModel bone = (BoneModel)boneItems[index];
            if (bone.skeleton != skeleton) {
                throw new RuntimeException("Bone has wrong skeleton: " + bone + ", " + bone.skeleton + " != " + skeleton);
            }
            if (bone.parent != null && bone.parent.skeleton != skeleton) {
                throw new RuntimeException("Bone parent has wrong skeleton: " + bone + ", " + bone.parent.skeleton + " != " + skeleton);
            }
            bone.index = index;
            bone.updateRuntimeBones();
            skeleton.skeletonData.bones.add(bone.boneData);
            runtimeBones.add(bone.runtimeBone);
            previewBones.add(bone.previewBone);
        }
        int slotCount = skeleton.slots.size;
        for (int index = 0; index < slotCount; ++index) {
            SlotModel slotModel = skeleton.slots.get(index);
            if (slotModel.skeleton != skeleton) {
                throw new RuntimeException("Slot has wrong skeleton: " + slotModel + ", " + slotModel.skeleton + " != " + skeleton);
            }
            slotModel.syncRuntimeSlotData(index);
            skeleton.skeletonData.slots.add(slotModel.runtimeSlot.slotData);
            runtimeSlots.add(slotModel.runtimeSlot);
            previewSlots.add(slotModel.previewSlot);
        }
        Array<SlotModel> activeDrawOrder = skeleton.getActiveDrawOrder();
        int drawOrderSize = activeDrawOrder.size;
        for (int index = 0; index < drawOrderSize; ++index) {
            SlotModel slotModel = activeDrawOrder.get(index);
            skeleton.runtimeDrawOrder.add(slotModel.runtimeSlot);
            skeleton.previewDrawOrder.add(slotModel.previewSlot);
        }
        Object[] attachmentItems = skeleton.attachments.items;
        int attachmentCount = skeleton.attachments.size;
        for (int index = 0; index < attachmentCount; ++index) {
            AttachmentModel attachmentModel = (AttachmentModel)attachmentItems[index];
            if (attachmentModel.getActiveSkeleton() != skeleton) {
                throw new RuntimeException("Attachment slot has wrong skeleton: " + attachmentModel + ", " + attachmentModel.getActiveSkeleton() + " != " + skeleton);
            }
            attachmentModel.skinBoundFlag = false;
            attachmentModel.displayedInSlot = false;
        }
        synchronized (skeleton.loadedImages) {
            skeleton.loadedImagesSnapshot.clear();
            skeleton.loadedImagesSnapshot.addAll(skeleton.loadedImages);
        }
        synchronized (skeleton.loadedAudio) {
            skeleton.loadedAudioSnapshot.clear();
            skeleton.loadedAudioSnapshot.addAll(skeleton.loadedAudio);
        }
        Object hoverItem = ModelUiBridge.getHoveredTreeItem();
        if (hoverItem instanceof SlotModel) {
            hoverItem = ((SlotModel)hoverItem).getResolvedAttachment();
        }
        if (hoverItem instanceof SkinPlaceholderModel) {
            hoverItem = ((SkinPlaceholderModel)hoverItem).getSkinAttachment();
        }
        if (hoverItem instanceof AttachmentModel) {
            loadAttachmentImage(skeleton, (AttachmentModel)hoverItem);
        }
        if (skeleton.tooltipImage != null) {
            loadImage(skeleton, skeleton.tooltipImage, null);
        }
        if (skeleton.playbackSkin != null) {
            for (AttachmentModel skinAttachment : skeleton.playbackSkin.attachments) {
                loadAttachmentImage(skeleton, skinAttachment);
            }
        }
        if (skeleton.previousSkin != null) {
            for (AttachmentModel skinAttachment : skeleton.previousSkin.attachments) {
                loadAttachmentImage(skeleton, skinAttachment);
            }
        }
        for (SkinModel pinnedSkin : skeleton.pinnedSkinsBackup) {
            for (AttachmentModel pinnedAttachment : pinnedSkin.attachments) {
                keepAttachmentImageLoaded(skeleton, pinnedAttachment);
            }
        }
        if (EditorGlobals.editor != null && EditorGlobals.editor.selectionMgr != null) {
            if (EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
                loadImage(skeleton, ((MeshEditMode)EditorGlobals.editor.selectionMgr).meshAttachmentModel.imageFileItem, null);
            }
            Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int index = 0; index < selectedCount; ++index) {
                Object selectedItem = selectedItems[index];
                if (!(selectedItem instanceof AttachmentModel)) continue;
                loadAttachmentImage(skeleton, (AttachmentModel)selectedItem);
            }
        }
        for (TransformConstraintModel transformConstraint : skeleton.transformConstraints) {
            transformConstraint.updateActive();
            if (!transformConstraint.active) continue;
            transformConstraint.updateRuntimeConstraint();
            skeleton.skeletonData.transformConstraints.add(transformConstraint.constraintData);
            skeleton.runtimeSkeleton.transformConstraints.add(transformConstraint.runtimeConstraint);
            skeleton.previewSkeleton.transformConstraints.add(transformConstraint.previewConstraint);
        }
        for (PathConstraintModel pathConstraint : skeleton.pathConstraints) {
            pathConstraint.updateActive();
            if (!pathConstraint.active) continue;
            pathConstraint.updateRuntimeConstraints();
            skeleton.skeletonData.pathConstraints.add(pathConstraint.constraintData);
            skeleton.runtimeSkeleton.pathConstraints.add(pathConstraint.runtimeConstraint);
            skeleton.previewSkeleton.pathConstraints.add(pathConstraint.previewConstraint);
        }
        for (IkConstraintModel ikConstraint : skeleton.ikConstraints) {
            ikConstraint.updateActive();
            if (!ikConstraint.active) continue;
            ikConstraint.updateRuntime();
            skeleton.skeletonData.ikConstraints.add(ikConstraint.constraintData);
            skeleton.runtimeSkeleton.ikConstraints.add(ikConstraint.runtimeConstraint);
            skeleton.previewSkeleton.ikConstraints.add(ikConstraint.previewConstraint);
        }
        for (int index = 0; index < attachmentCount; ++index) {
            AttachmentModel attachmentModel = (AttachmentModel)attachmentItems[index];
            if (!(attachmentModel instanceof PathAttachmentModel)) continue;
            ((PathAttachmentModel)attachmentModel).syncPathAttachment();
        }
        Skin runtimeSkin = skeleton.defaultSkin;
        runtimeSkin.attachmentMap.clear(1024);
        runtimeSkin.bones.clear();
        runtimeSkin.constraints.clear();
        if (!com.ownProject.rigflow.editor.physics.SpringPhysicsManager.isEmpty()) {
            com.ownProject.rigflow.editor.physics.SpringPhysicsManager.syncToSkeleton(skeleton);
        }
        skeleton.runtimeSkeleton.rebuildUpdateCache();
        skeleton.runtimeSkeleton.updateWorldTransform();
        skeleton.tempDrawOrder.clear();
        Object[] drawOrderItems = skeleton.tempDrawOrder.setSize(skeleton.slots.size);
        for (int index = 0; index < attachmentCount; ++index) {
            AttachmentModel attachment = (AttachmentModel)attachmentItems[index];
            if (attachment.skinPlaceholder != null) continue;
            if (attachment instanceof SkinPlaceholderModel) {
                setSkinAttachment(skeleton, attachment, ((SkinPlaceholderModel)attachment).emptyAttachmentModel);
                continue;
            }
            setSkinAttachment(skeleton, attachment, attachment);
        }
        boolean activeSkinPinned = false;
        for (int skinIndex = skeleton.pinnedSkins.size - 1; skinIndex >= 0; --skinIndex) {
            SkinModel pinnedSkin = (SkinModel)skeleton.pinnedSkins.get(skinIndex);
            int skinAttachmentCount = pinnedSkin.attachments.size;
            for (int index = 0; index < skinAttachmentCount; ++index) {
                AttachmentModel pinnedAttachment = pinnedSkin.attachments.get(index);
                if (!EditorGlobals.editor.animateMode && pinnedAttachment.slot.activeAttachment == null) continue;
                setSkinAttachment(skeleton, pinnedAttachment.skinPlaceholder, pinnedAttachment);
                if (pinnedSkin == skeleton.skin) continue;
                pinnedAttachment.updateAttachment();
            }
            if (pinnedSkin == skeleton.skin) {
                activeSkinPinned = true;
            }
        }
        if (skeleton.skin != null && !activeSkinPinned) {
            int skinAttachmentCount = skeleton.skin.attachments.size;
            for (int index = 0; index < skinAttachmentCount; ++index) {
                AttachmentModel skinAttachment = skeleton.skin.attachments.get(index);
                setSkinAttachment(skeleton, skinAttachment.skinPlaceholder, skinAttachment);
            }
        }
        int drawOrderCount = skeleton.tempDrawOrder.size;
        for (int index = 0; index < drawOrderCount; ++index) {
            Attachment runtimeAttachment = (Attachment)drawOrderItems[index];
            SlotModel slot = skeleton.slots.get(index);
            slot.runtimeSlot.setAttachment(runtimeAttachment);
            if (runtimeAttachment == null) continue;
            AttachmentModel attachmentModel = ((AttachmentModelSource)runtimeAttachment).getAttachmentModel();
            attachmentModel.displayedInSlot = true;
        }
        AnimationModel selectedAnimation = skeleton.getSelectedAnimation(true);
        loadAnimationImages(skeleton, selectedAnimation);
        if (skeleton.savedTimelineGroups != null) {
            loadTimelineImages(skeleton, skeleton.savedTimelineGroups);
        }
        loadAnimationImages(skeleton, skeleton.playbackAnimation);
        int trackCount = skeleton.previewTracks.size;
        for (int index = 0; index < trackCount; ++index) {
            loadAnimationImages(skeleton, skeleton.previewTracks.get(index));
        }
        loadAnimationAudio(skeleton, selectedAnimation);
        loadAnimationAudio(skeleton, skeleton.playbackAudioAnimation);
        for (ImageFileItem imageFile : skeleton.loadedImagesSnapshot) {
            imageFile.unload();
        }
        for (AudioFileItem audioFileItem : skeleton.loadedAudioSnapshot) {
            audioFileItem.unload();
        }
        if (skeleton.imagesNode != null) {
            synchronized (skeleton.imagesNode.nodesByPath) {
                for (int index = 0; index < attachmentCount; ++index) {
                    AttachmentModel imageAttachment = (AttachmentModel)attachmentItems[index];
                    if (imageAttachment instanceof RenamableItem) {
                        RenamableItem renamableItem = (RenamableItem)imageAttachment;
                        String resolvedImagePath = renamableItem.getResolvedImagePath();
                        ItemTreeNode node = skeleton.imagesNode.getNodeByPath(resolvedImagePath);
                        if (node == null && (resolvedImagePath.endsWith(".png") || resolvedImagePath.endsWith(".jpg") || resolvedImagePath.endsWith(".jpeg"))) {
                            node = skeleton.imagesNode.getNodeByPath(EditorGlobals.removeExtension(resolvedImagePath));
                        }
                        if (node != null && node.getValue() instanceof ImageFileItem) {
                            renamableItem.setImageFileItem((ImageFileItem)node.getValue());
                        } else {
                            renamableItem.setImageFileItem(null);
                        }
                    }
                    if (!updateAllAttachments && !imageAttachment.skinBoundFlag && !imageAttachment.displayedInSlot) continue;
                    imageAttachment.updateAttachment();
                }
            }
        } else {
            for (int index = 0; index < attachmentCount; ++index) {
                AttachmentModel imageAttachment = (AttachmentModel)attachmentItems[index];
                if (!updateAllAttachments && !imageAttachment.skinBoundFlag && !imageAttachment.displayedInSlot) continue;
                imageAttachment.updateAttachment();
            }
        }
        if (skeleton.audioNode != null) {
            synchronized (skeleton.audioNode.nodesByPath) {
                int eventCount = skeleton.events.size;
                for (int index = 0; index < eventCount; ++index) {
                    skeleton.events.get(index).updateEventData();
                }
            }
        } else {
            int eventCount = skeleton.events.size;
            for (int index = 0; index < eventCount; ++index) {
                skeleton.events.get(index).updateEventData();
            }
        }
        if (EditorGlobals.editor.animateMode || ModelUiBridge.isPreviewViewShown()) {
            skeleton.previewSkeleton.rebuildUpdateCache();
            skeleton.previewSkeleton.updateWorldTransform();
        }
        skeleton.boneUpdateCount = 0;
        skeleton.updatingWorldTransform = true;
        skeleton.runtimeSkeleton.updateWorldTransform();
        skeleton.updatingWorldTransform = false;
    }

    private static void activateSkinBones(SkinModel skin) {
        Array<BoneModel> skinBones = skin.bones;
        int boneCount = skinBones.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel bone = skinBones.get(j);
            do {
                bone.active = true;
            } while ((bone = bone.parent) != null && !bone.active);
        }
    }

    private static void setSkinAttachment(SkeletonModel skeleton, AttachmentModel slotAttachment, AttachmentModel source) {
        Attachment runtimeAttachment = source.getAttachment();
        int slotIndex = slotAttachment.slot.slotData.index;
        skeleton.defaultSkin.setAttachment(slotIndex, slotAttachment.name, runtimeAttachment);
        boolean isCurrent = slotAttachment.isCurrentAttachment();
        if (isCurrent || slotAttachment.isSlotActiveAttachment()) {
            loadAttachmentImage(skeleton, source);
        }
        if (!isCurrent) {
            return;
        }
        skeleton.tempDrawOrder.set(slotIndex, runtimeAttachment);
    }

    private static void loadAnimationImages(SkeletonModel skeleton, AnimationModel animation) {
        if (animation != null) {
            loadTimelineImages(skeleton, animation.timelineGroups);
        }
    }

    private static void loadTimelineImages(SkeletonModel skeleton, Array<TimelineGroupModel> timelineGroups) {
        int groupCount = timelineGroups.size;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel timelineGroup = timelineGroups.get(j);
            int timelineCount = timelineGroup.timelines.size;
            for (int k = 0; k < timelineCount; ++k) {
                TimelineModel timelineModel = timelineGroup.timelines.get(k);
                if (timelineModel.timelineClass != AttachmentTimeline.class) continue;
                Object[] keys = timelineModel.keys.items;
                int keyCount = timelineModel.keys.size;
                for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                    AnimationKey animKey = (AnimationKey)keys[keyIndex];
                    AttachmentModel attachment = animKey.attachmentModel;
                    if (attachment == null) continue;
                    if (attachment.isSkinPlaceholder()) {
                        EditorSlot runtimeSlot = attachment.slot.runtimeSlot;
                        SlotData slotData = runtimeSlot.slotData;
                        Attachment runtimeAttachment = skeleton.defaultSkin.getAttachment(slotData.index, attachment.name);
                        attachment = runtimeAttachment == null ? null : ((AttachmentModelSource)runtimeAttachment).getAttachmentModel();
                    }
                    if (attachment == null) continue;
                    loadAttachmentImage(skeleton, attachment);
                }
            }
        }
    }

    private static void keepAttachmentImageLoaded(SkeletonModel skeleton, AttachmentModel attachment) {
        ImageFileItem imageFile = null;
        if (attachment instanceof RegionAttachmentModel) {
            imageFile = ((RegionAttachmentModel)attachment).imageFileItem;
        } else if (attachment instanceof MeshAttachmentModel) {
            imageFile = ((MeshAttachmentModel)attachment).imageFileItem;
        }
        if (imageFile != null) {
            attachment.skinBoundFlag = true;
            skeleton.loadedImagesSnapshot.removeValue(imageFile, true);
        }
    }

    private static void loadAttachmentImage(SkeletonModel skeleton, AttachmentModel attachment) {
        if (attachment instanceof RegionAttachmentModel) {
            loadImage(skeleton, ((RegionAttachmentModel)attachment).imageFileItem, attachment);
        } else if (attachment instanceof MeshAttachmentModel) {
            loadImage(skeleton, ((MeshAttachmentModel)attachment).imageFileItem, attachment);
        }
        attachment.skinBoundFlag = true;
    }

    private static void loadImage(SkeletonModel skeleton, ImageFileItem imageFileItem, AttachmentModel attachment) {
        if (imageFileItem != null) {
            if (!imageFileItem.loadFailed && imageFileItem.startLoading() && attachment instanceof RenamableItem) {
                ((RenamableItem)attachment).setImageFileItem(imageFileItem);
                attachment.updateAttachment();
            }
            skeleton.loadedImagesSnapshot.removeValue(imageFileItem, true);
        }
    }

    private static void loadAnimationAudio(SkeletonModel skeleton, AnimationModel animation) {
        if (animation == null) {
            return;
        }
        TimelineGroupModel eventTimelineGroup = animation.getEventTimelineGroup();
        if (eventTimelineGroup == null) {
            return;
        }
        int timelineCount = eventTimelineGroup.timelines.size;
        for (int j = 0; j < timelineCount; ++j) {
            TimelineModel timeline = eventTimelineGroup.timelines.get(j);
            if (!timeline.event.hasAudioPath()) continue;
            AudioFileItem audioFile = timeline.event.audioFile;
            if (audioFile == null) continue;
            if (!audioFile.loadFailed) {
                audioFile.startLoading();
            }
            skeleton.loadedAudioSnapshot.removeValue(audioFile, true);
        }
    }

    public static void updateAudioSources(SkeletonModel skeleton, AnimationModel animation) {
        if (animation == null) {
            return;
        }
        TimelineGroupModel eventTimelineGroup = animation.getEventTimelineGroup();
        if (eventTimelineGroup == null) {
            return;
        }
        Array<AnimationKey> staleKeys = new Array<>();
        for (AnimationKey activeKey : EditorGlobals.editor.audioManager.getActiveKeys()) {
            if (activeKey.timeline.timelineGroup.animation.skeleton != skeleton) continue;
            staleKeys.add(activeKey);
        }
        FileHandle audioFolder = skeleton.audioNode != null ? skeleton.audioNode.getFile() : null;
        int timelineCount = eventTimelineGroup.timelines.size;
        for (int j = 0; j < timelineCount; ++j) {
            TimelineModel timelineModel = eventTimelineGroup.timelines.get(j);
            if (!timelineModel.event.hasAudioPath() || !timelineModel.event.exportEnabled) continue;
            AudioFileItem audioFile = timelineModel.event.audioFile;
            if (audioFile == null) continue;
            String soundPath = audioFolder != null ? audioFolder.child(audioFile.relativePath).path() : audioFile.relativePath;
            Object[] keys = timelineModel.keys.items;
            int keyCount = timelineModel.keys.size;
            for (int k = 0; k < keyCount; ++k) {
                AnimationKey key = (AnimationKey)keys[k];
                float timeSeconds = key.time / skeleton.project.fps;
                AudioManager audioManager = EditorGlobals.editor.audioManager;
                if (audioManager.isReady) {
                    synchronized (audioManager.audioBuffers) {
                        AudioSourcePair audioSource = audioManager.audioSources.get(key);
                        if (audioSource == null) {
                            audioSource = new AudioSourcePair();
                            if (tryCreateSources(audioSource)) {
                                audioSource.animationKey = key;
                                audioSource.audioPath = soundPath;
                                audioSource.startTime = timeSeconds;
                                audioManager.audioSources.put(key, audioSource);
                            }
                        } else if (!audioSource.audioPath.equals(soundPath) || audioSource.startTime != timeSeconds) {
                            audioSource.audioPath = soundPath;
                            audioSource.startTime = timeSeconds;
                            audioSource.isPlaying = false;
                            audioSource.stop();
                        }
                    }
                }
                staleKeys.removeValue(key, true);
            }
        }
        for (AnimationKey staleKey : staleKeys) {
            EditorGlobals.editor.audioManager.removeSource(staleKey);
        }
    }

    private static boolean tryCreateSources(AudioSourcePair audioSource) {
        try {
            audioSource.createSources();
        }
        catch (Throwable e) {
            EditorGlobals.logError("Audio source could not be created:", e);
            return false;
        }
        return true;
    }

    public static void syncFromRuntime(SkeletonModel skeleton) {
        Object[] slotItems = skeleton.slots.items;
        int slotCount = skeleton.slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slot = (SlotModel)slotItems[j];
            EditorSlot editorSlot = slot.runtimeSlot;
            AttachmentModelSource modelSource = (AttachmentModelSource)editorSlot.attachment;
            AttachmentModel attachmentModel = modelSource == null ? null : modelSource.getAttachmentModel();
            if (!(attachmentModel instanceof VertexAttachmentModel)) continue;
            VertexAttachmentModel model = (VertexAttachmentModel)attachmentModel;
            model.weights.floatItems.size = 0;
            model.weights.floatItems.addAll(editorSlot.deform);
        }
        Array<ConstraintSolver> ikConstraintList = skeleton.runtimeSkeleton.ikConstraints;
        Array<ConstraintSolver> transformConstraintList = skeleton.runtimeSkeleton.transformConstraints;
        Array<ConstraintSolver> pathConstraintList = skeleton.runtimeSkeleton.pathConstraints;
        int ikCount = ikConstraintList.size;
        for (int index = 0; index < ikCount; ++index) {
            EditorIkConstraintAdapter editorIkConstraintAdapter = (EditorIkConstraintAdapter)ikConstraintList.get(index);
            IkConstraintModel ikConstraintModel = editorIkConstraintAdapter.ikConstraintModel;
            ikConstraintModel.animateMix = editorIkConstraintAdapter.mix;
            ikConstraintModel.animateSoftness = editorIkConstraintAdapter.softness;
            ikConstraintModel.animateBendDirection = editorIkConstraintAdapter.bendDirection;
            ikConstraintModel.animateStretch = editorIkConstraintAdapter.stretch;
            ikConstraintModel.animateCompress = editorIkConstraintAdapter.compress;
        }
        int transformCount = transformConstraintList.size;
        for (int index = 0; index < transformCount; ++index) {
            EditorTransformConstraintAdapter editorTransformConstraintAdapter = (EditorTransformConstraintAdapter)transformConstraintList.get(index);
            TransformConstraintModel transformConstraintModel = editorTransformConstraintAdapter.transformConstraintModel;
            transformConstraintModel.animateRotateMix = editorTransformConstraintAdapter.rotateMix;
            transformConstraintModel.animateTranslateMix = editorTransformConstraintAdapter.translateMix;
            transformConstraintModel.animateScaleMix = editorTransformConstraintAdapter.scaleMix;
            transformConstraintModel.animateShearMix = editorTransformConstraintAdapter.shearMix;
        }
        int pathCount = pathConstraintList.size;
        for (int index = 0; index < pathCount; ++index) {
            EditorPathConstraintAdapter editorPathConstraintAdapter = (EditorPathConstraintAdapter)pathConstraintList.get(index);
            PathConstraintModel pathConstraintModel = editorPathConstraintAdapter.pathConstraintModel;
            pathConstraintModel.animatePosition = editorPathConstraintAdapter.position;
            pathConstraintModel.animateSpacing = editorPathConstraintAdapter.spacing;
            pathConstraintModel.animateRotateMix = editorPathConstraintAdapter.rotateMix;
            pathConstraintModel.animateTranslateMix = editorPathConstraintAdapter.translateMix;
        }
        skeleton.runtimeSkeleton.rebuildUpdateCache();
        skeleton.runtimeSkeleton.updateWorldTransform();
        Array<Bone> runtimeBones = skeleton.runtimeSkeleton.bones;
        int boneCount = runtimeBones.size;
        for (int index = 0; index < boneCount; ++index) {
            EditorBone editorBone = (EditorBone)runtimeBones.get(index);
            BoneModel boneModel = editorBone.boneModel;
            boneModel.animateX = editorBone.x;
            boneModel.animateY = editorBone.y;
            boneModel.animateRotation = editorBone.rotation;
            boneModel.animateScaleX = editorBone.scaleX;
            boneModel.animateScaleY = editorBone.scaleY;
            boneModel.animateShearX = editorBone.shearX;
            boneModel.animateShearY = editorBone.shearY;
        }
        Object[] runtimeDrawOrder = skeleton.runtimeSkeleton.drawOrder.items;
        Object[] modelDrawOrder = skeleton.drawOrder.items;
        int drawOrderCount = skeleton.runtimeSkeleton.drawOrder.size;
        for (int j = 0; j < drawOrderCount; ++j) {
            EditorSlot editorSlot = (EditorSlot)runtimeDrawOrder[j];
            int modelDrawOrderCount = skeleton.drawOrder.size;
            for (int k = 0; k < modelDrawOrderCount; ++k) {
                if (editorSlot.slotModel == modelDrawOrder[k]) {
                    if (j == k) break;
                    skeleton.drawOrder.swap(j, k);
                    break;
                }
            }
        }
        ModelUiBridge.updateDrawOrderNodes(skeleton);
        int numSlots = skeleton.slots.size;
        for (int j = 0; j < numSlots; ++j) {
            SlotModel slotModel = (SlotModel)slotItems[j];
            EditorSlot slotModelRuntimeSlot = slotModel.runtimeSlot;
            slotModel.animateColor.set(slotModelRuntimeSlot.color);
            if (slotModel.hasDarkColor) {
                slotModel.animatedDarkColor.set(slotModelRuntimeSlot.darkColor);
            }
            AttachmentModelSource attachment = (AttachmentModelSource)slotModelRuntimeSlot.attachment;
            AttachmentModel attachmentModel = attachment == null ? null : attachment.getAttachmentModel();
            AttachmentModel slotAttachment = attachmentModel;
            if (attachmentModel != null && attachmentModel.hasSkinPlaceholder()) {
                slotAttachment = attachmentModel.skinPlaceholder;
            }
            AttachmentModel oldAttachment = slotModel.animateAttachment;
            if (oldAttachment != null && oldAttachment != slotAttachment) {
                if (oldAttachment.isSkinPlaceholder()) {
                    oldAttachment = ((SkinPlaceholderModel)oldAttachment).getSkinAttachment();
                }
                if (oldAttachment != null) {
                    oldAttachment.displayedInSlot = false;
                }
            }
            slotModel.animateAttachment = slotAttachment;
            ItemTreeNode itemTreeNode = slotModel.getItemTreeNode(true);
            if (itemTreeNode != null) {
                Object[] children = itemTreeNode.getChildren().items;
                int childCount = itemTreeNode.getChildren().size;
                for (int k = 0; k < childCount; ++k) {
                    ItemTreeNode childNode = (ItemTreeNode)children[k];
                    childNode.visibilityWidget.setItemVisible(childNode.getValue() == slotAttachment, false);
                }
            }
            if (attachmentModel == null) continue;
            attachmentModel.displayedInSlot = true;
            attachmentModel.updateAttachment();
        }
        ModelUiBridge.syncActiveSlotColor(skeleton);
    }
}
