package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.esotericsoftware.reflectasm.FieldAccess;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.viewport.AttachmentBoundsCache;

public abstract class AttachmentModel extends EditorModelBase implements DeletableModel, DuplicatableModel, ColorableModel, EditorNodeItem, SelectableModel {
    private static FieldAccess fieldAccess = FieldAccess.get(Attachment.class);
    private static int nameFieldIndex = fieldAccess.getIndex("name");
    private static final Matrix3 scratchMatrix = new Matrix3();
    public static AttachmentModel hoveredAttachment;
    @ModelField(id=1001, group="identity")
    public SlotModel slot;
    @ModelField(id=1002, group="identity")
    public String name;
    @Deprecated
    @ModelField(id=9001, group="legacy")
    public boolean legacyVisible;
    @Deprecated
    @ModelField(id=9002, group="legacy")
    public boolean legacyActive;
    @ModelField(id=1003, group="identity")
    public SkinPlaceholderModel skinPlaceholder;
    @ModelField(id=1004, group="identity")
    public boolean exportEnabled = true;
    @ModelField(id=1005, group="identity")
    public SkinModel skin;
    @ModelField(id=1006, group="identity")
    public boolean selectable = true;
    @ModelField(id=2001, group="setup")
    public boolean deformEnabled;
    @ModelField(id=9003, group="legacy")
    @Deprecated
    public boolean legacyExportFlag;
    @ModelField(id=9004, group="legacy")
    @Deprecated
    public int legacyId;
    public boolean supportsColor = true;
    public boolean isOverlayAttachment;
    public boolean skinBoundFlag;
    public boolean displayedInSlot;

    public AttachmentModel() {
    }

    public AttachmentModel(AttachmentModel source, SkeletonModel skeletonModel) {
        this.slot = skeletonModel.findSlot(source.slot.name);
        if (this.slot == null) {
            throw new RuntimeException("Slot not found: " + source.slot.name);
        }
        this.name = source.name;
        if (source.skinPlaceholder != null) {
            SkinPlaceholderModel placeholder = skeletonModel.findSkinPlaceholder(this.slot, source.skinPlaceholder.name);
            if (placeholder == null) {
                throw new RuntimeException("Skin placeholder not found: " + source.skinPlaceholder.name);
            }
            this.skinPlaceholder = placeholder;
        }
        this.exportEnabled = source.exportEnabled;
        if (source.skin != null) {
            this.skin = (SkinModel)skeletonModel.skinsRoot.findItemByPath(source.skin.getFullPath());
            if (this.skin == null) {
                throw new RuntimeException("Skin not found: " + source.skin.getFullPath());
            }
        }
        this.selectable = source.selectable;
    }

    public abstract Attachment getAttachment();

    public abstract float getHitDistance(Vector2 point);

    public void updateAttachment() {
        try {
            Attachment attachment = this.getAttachment();
            if (attachment != null) {
                fieldAccess.set(attachment, nameFieldIndex, this.name);
            }
        }
        catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }

    public boolean isCurrentAttachment() {
        if (this == hoveredAttachment) {
            return true;
        }
        AttachmentModel slotAttachment = this.slot.getCurrentAttachment();
        if (this.skinPlaceholder != null) {
            if (slotAttachment != this.skinPlaceholder) {
                return false;
            }
            return this.skin == this.slot.skeleton.skin;
        }
        return slotAttachment == this;
    }

    public boolean isSlotActiveAttachment() {
        return this.slot.activeAttachment == this;
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String name, boolean sort) {
        this.name = name;
        if (sort) {
            EditorGlobals.recordAndSort(this.slot.skeleton.attachments);
        }
    }

    @Override
    public void delete() {
        this.slot.skeleton.deleteAttachment(this, true, true);
    }

    @Override
    public Object duplicate(boolean duplicateKeys) {
        AttachmentModel duplicate = EditorGlobals.projectActions.duplicateAttachment(this, this.slot, true, duplicateKeys, null);
        duplicate.slot.setCurrentAttachment(duplicate, true);
        EditorGlobals.editor.invalidateActiveSkeleton();
        return duplicate;
    }

    @Override
    public Array<AttachmentModel> getNameSiblings() {
        Array<AttachmentModel> siblings = new Array<>();
        if (this.hasSkinPlaceholder()) {
            return siblings;
        }
        for (AttachmentModel attachment : this.slot.skeleton.attachments) {
            if (attachment.slot != this.slot || attachment.skinPlaceholder != null) continue;
            siblings.add(attachment);
        }
        return siblings;
    }

    public String toString() {
        return this.name;
    }

    public void moveToBone(BoneModel bone) {
    }

    public void setLocalTransform(float x, float y, float rotation, float scaleX, float scaleY) {
    }

    public void rebindToBone(BoneModel bone) {
    }

    public void setSlot(SlotModel newSlot, boolean keepWorldTransform) {
        if (newSlot == null) {
            throw new IllegalArgumentException("newSlot cannot be null.");
        }
        if (this.slot != null) {
            if (this.slot.skeleton != newSlot.skeleton) {
                throw new RuntimeException("Must be same skeleton.");
            }
            if (keepWorldTransform) {
                this.moveToBone(newSlot.bone);
            }
            if (this.slot.activeAttachment == this) {
                UndoManager.record(this.slot);
                this.slot.activeAttachment = null;
            }
            if (this.slot.skeleton.removeAttachmentKeys(this, false)) {
                ModelUiBridge.showToast(EditorGlobals.localize("Attachment keys have been deleted."));
            }
        }
        UndoManager.record(this);
        this.slot = newSlot;
        this.updateAttachment();
    }

    public boolean isSkinPlaceholder() {
        return this instanceof SkinPlaceholderModel;
    }

    public boolean hasSkinPlaceholder() {
        return this.skinPlaceholder != null;
    }

    public void removeFromSkinPlaceholder() {
        if (this.skinPlaceholder == null) {
            return;
        }
        UndoManager.record(this);
        this.skinPlaceholder = null;
        UndoManager.record(this.skin.attachments);
        this.skin.attachments.removeValue(this, true);
        this.skin = null;
    }

    public boolean isExported() {
        if (this.exportEnabled) {
            return true;
        }
        return this.findKeyingAnimation() != null;
    }

    public AnimationModel findKeyingAnimation() {
        if (this.exportEnabled) {
            return null;
        }
        Array<AnimationModel> animations = this.slot.skeleton.animations;
        int animationCount = animations.size;
        for (int j = 0; j < animationCount; ++j) {
            AnimationModel animation = animations.get(j);
            if (!animation.exportEnabled || !animation.skeleton.exportEnabled) continue;
            Array<TimelineGroupModel> timelineGroups = animation.timelineGroups;
            int groupCount = timelineGroups.size;
            for (int k = 0; k < groupCount; ++k) {
                TimelineGroupModel timelineGroupModel = timelineGroups.get(k);
                for (TimelineModel timeline : timelineGroupModel.timelines) {
                    if (timeline.slot != this.slot) continue;
                    if (timeline.timelineClass == AttachmentTimeline.class) {
                        for (AnimationKey animationKey : timeline.keys) {
                            if (animationKey.attachmentModel != this) continue;
                            return animation;
                        }
                        continue;
                    }
                    if (timeline.targetAttachment != this) continue;
                    return animation;
                }
            }
        }
        return null;
    }

    public Vector2 toLocal(Vector2 point) {
        try {
            return point.mul(scratchMatrix.set(this.slot.bone.getWorldMatrix()).inv());
        }
        catch (GdxRuntimeException e) {
            return point;
        }
    }

    public Vector2 toWorld(Vector2 point) {
        return point.mul(this.slot.bone.getWorldMatrix());
    }

    public void resetToSetupPose() {
    }

    public boolean isViewportVisible(boolean forSelection, boolean animateMode) {
        if (forSelection) {
            if (this.supportsColor && !EditorGlobals.prefs.showRegions) {
                return false;
            }
            if (this.isOverlayAttachment && !EditorGlobals.prefs.showOthers) {
                return false;
            }
            if (!this.selectable) {
                return false;
            }
        }
        if (!(this.isCurrentAttachment() && this.slot != null && this.slot.visible && this.slot.skeleton.visible)) {
            return false;
        }
        return this.slot.isResolvedAttachmentActive();
    }

    public boolean isKeyedInAnimations() {
        return false;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.slot.skeleton;
    }

    public abstract String getTypeName();

    public void transferToSkeleton(SkeletonModel skeletonModel, SlotModel slotModel) {
        this.removeFromSkinPlaceholder();
        this.slot = slotModel;
        this.skinPlaceholder = null;
        this.skin = null;
        if (!slotModel.skeleton.attachments.contains(this, true)) {
            UndoManager.record(slotModel.skeleton.attachments);
            slotModel.skeleton.attachments.add(this);
            this.setItemName(this.name, true);
        }
    }

    public static void removeDuplicateAttachments(SkeletonModel skeletonModel) {
        Object[] attachmentItems = skeletonModel.attachments.items;
        UnstableOrderedSet<AttachmentBoundsCache> boundsCaches = new UnstableOrderedSet<>((int)(skeletonModel.attachments.size * 0.1f));
        int count = skeletonModel.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentBoundsCache key = new AttachmentBoundsCache();
            key.attachmentModel = (AttachmentModel)attachmentItems[j];
            if (!boundsCaches.add(key)) {
                ProjectIO.removeWithWarning(key.attachmentModel, "Removed attachment (duplicate): " + EditorGlobals.describeAttachment(key.attachmentModel));
                AttachmentBoundsCache existing = boundsCaches.get(key);
                if (existing.attachmentModel == key.attachmentModel) {
                    skeletonModel.attachments.removeIndex(j);
                    --count;
                    --j;
                    continue;
                }
                skeletonModel.deleteAttachment(key.attachmentModel, true, false);
                break;
            }
        }
    }

    public static AttachmentModel copyAttachment(AttachmentModel source, SkeletonModel skeletonModel) {
        if (source instanceof RegionAttachmentModel) {
            return new RegionAttachmentModel((RegionAttachmentModel)source, skeletonModel);
        }
        if (source instanceof MeshAttachmentModel) {
            return new MeshAttachmentModel((MeshAttachmentModel)source, skeletonModel);
        }
        if (source instanceof SkinPlaceholderModel) {
            return new SkinPlaceholderModel((SkinPlaceholderModel)source, skeletonModel);
        }
        if (source instanceof BoundingBoxAttachmentModel) {
            return new BoundingBoxAttachmentModel((BoundingBoxAttachmentModel)source, skeletonModel);
        }
        if (source instanceof ClippingAttachmentModel) {
            return new ClippingAttachmentModel((ClippingAttachmentModel)source, skeletonModel);
        }
        if (source instanceof PathAttachmentModel) {
            return new PathAttachmentModel((PathAttachmentModel)source, skeletonModel);
        }
        if (source instanceof PointAttachmentModel) {
            return new PointAttachmentModel((PointAttachmentModel)source, skeletonModel);
        }
        if (source instanceof SkeletonAttachmentModel) {
            return new SkeletonAttachmentModel((SkeletonAttachmentModel)source, skeletonModel);
        }
        throw new RuntimeException("Unknown attachment type: " + source.getClass());
    }
}

