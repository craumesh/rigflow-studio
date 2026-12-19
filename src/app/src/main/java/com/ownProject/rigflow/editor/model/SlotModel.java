package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.properties.slot.SlotDarkColorSource;
import com.ownProject.rigflow.editor.runtime.BlendMode;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class SlotModel extends DrawOrderModel implements DeletableModel, DuplicatableModel, ColorableModel, EditorNodeItem, AnimationKeyedItem, SelectableModel, PostLoadNormalizable, TooltipProvider {
    @ModelField(id=1101, group="identity")
    public SkeletonModel skeleton;
    @ModelField(id=1102, group="identity")
    public String name;
    @ModelField(id=1103, group="identity")
    public BoneModel bone;
    @ModelField(id=1104, group="identity")
    public boolean visible = true;
    @ModelField(id=3101, group="animate")
    public Color animateColor = new Color(Color.WHITE);
    @ModelField(id=2101, group="setup")
    public Color setupColor = new Color(Color.WHITE);
    @ModelField(id=9101, group="legacy")
    @Deprecated
    public boolean legacyExpanded;
    @ModelField(id=2102, group="setup")
    public BlendMode blendMode = BlendMode.normal;
    @ModelField(id=1105, group="identity")
    public AttachmentModel animateAttachment;
    @ModelField(id=1106, group="identity")
    public AttachmentModel activeAttachment;
    @ModelField(id=3102, group="animate")
    public Color animatedDarkColor = new Color(Color.BLACK);
    @ModelField(id=2103, group="setup")
    public Color setupDarkColor = new Color(Color.BLACK);
    @ModelField(id=1107, group="identity")
    public boolean hasDarkColor;
    @ModelField(id=9102, group="legacy")
    @Deprecated
    public int legacyId;
    public MutableSlotData slotData = new MutableSlotData();
    public EditorSlot runtimeSlot = new EditorSlot(this.slotData);
    public EditorSlot previewSlot = new EditorSlot(this.slotData);
    public final DrawOrderEntryModel drawOrderPart = new DrawOrderEntryModel(this);
    public final ColorableModel darkColorSource = new SlotDarkColorSource(this);

    public SlotModel() {
    }

    public SlotModel(SlotModel source, SkeletonModel skeletonModel) {
        super(source);
        this.skeleton = skeletonModel;
        this.name = source.name;
        this.bone = skeletonModel.findBone(source.bone.name);
        if (this.bone == null) {
            throw new RuntimeException("Bone not found: " + source.bone.name);
        }
        this.visible = source.visible;
        this.blendMode = source.blendMode;
        this.animateColor.set(source.animateColor);
        this.animatedDarkColor.set(source.animatedDarkColor);
        this.setupColor.set(source.setupColor);
        this.setupDarkColor.set(source.setupDarkColor);
        this.hasDarkColor = source.hasDarkColor;
    }

    @Override
    public void normalizeLoaded() {
        if (this.legacyExpanded) {
            this.blendMode = BlendMode.additive;
        }
        this.name = this.name.trim();
        this.syncRuntimeSlot();
    }

    @Override
    public void validateLoaded() {
        if (ProjectIO.loadVersion() <= 8) {
            Object[] attachmentItems = this.skeleton.attachments.items;
            int count = this.skeleton.attachments.size;
            for (int j = 0; j < count; ++j) {
                AttachmentModel attachment = (AttachmentModel)attachmentItems[j];
                if (attachment.slot == this && attachment.skinPlaceholder == null && attachment.legacyActive) {
                    this.activeAttachment = attachment;
                    break;
                }
            }
            this.syncRuntimeSlot();
        }
        if (ProjectIO.loadVersion() <= 10) {
            if (this.activeAttachment != null && !this.skeleton.attachments.contains(this.activeAttachment, true)) {
                if (this.animateAttachment == this.activeAttachment) {
                    this.animateAttachment = null;
                }
                this.activeAttachment = null;
            }
            if (this.animateAttachment != null && !this.skeleton.attachments.contains(this.animateAttachment, true)) {
                this.animateAttachment = null;
            }
        }
        if (this.activeAttachment != null && this.activeAttachment.slot != this) {
            this.activeAttachment = null;
        }
    }

    public void syncRuntimeSlot() {
        this.syncRuntimeSlotData(this.skeleton.slots.indexOf(this, true));
    }

    public void syncRuntimeSlotData(int slotIndex) {
        this.slotData.setIndex(slotIndex);
        this.slotData.name = this.name;
        this.slotData.boneData = this.bone.boneData;
        if (this.blendMode == null) {
            throw new IllegalArgumentException("blendMode cannot be null.");
        }
        this.slotData.blendMode = this.blendMode;
        this.slotData.color.set(this.setupColor);
        this.slotData.darkColor.set(this.hasDarkColor ? this.setupDarkColor : Color.BLACK);
        this.runtimeSlot.slotModel = this;
        this.runtimeSlot.setBone(this.bone.runtimeBone);
        this.runtimeSlot.color.set(this.getCurrentColor());
        this.runtimeSlot.darkColor.set(this.getCurrentDarkColor());
        String attachmentName;
        if (this.activeAttachment == null) {
            attachmentName = null;
        } else {
            attachmentName = this.activeAttachment.hasSkinPlaceholder() ? this.activeAttachment.skinPlaceholder.name : this.activeAttachment.name;
        }
        this.slotData.attachmentName = attachmentName;
        this.previewSlot.slotModel = this;
        this.previewSlot.setBone(this.bone.previewBone);
        this.previewSlot.color.set(this.animateColor);
        this.previewSlot.darkColor.set(this.animatedDarkColor);
    }

    public boolean isResolvedAttachmentActive() {
        AttachmentModel attachment = this.getResolvedAttachment();
        if (attachment == null) {
            return false;
        }
        return attachment.displayedInSlot;
    }

    public AttachmentModel getCurrentAttachment() {
        return EditorGlobals.editor.animateMode ? this.animateAttachment : this.activeAttachment;
    }

    public void setCurrentAttachment(AttachmentModel attachment, boolean recordUndo) {
        if (attachment != null && attachment.hasSkinPlaceholder()) {
            attachment = attachment.skinPlaceholder;
        }
        if (attachment == this.getCurrentAttachment()) {
            return;
        }
        if (recordUndo) {
            UndoManager.record(this);
        }
        if (EditorGlobals.editor.animateMode) {
            this.animateAttachment = attachment;
        } else {
            this.activeAttachment = attachment;
        }
    }

    public AttachmentModel getResolvedAttachment() {
        AttachmentModel attachment = this.getCurrentAttachment();
        if (attachment != null && attachment.isSkinPlaceholder()) {
            attachment = ((SkinPlaceholderModel)attachment).getSkinAttachment();
        }
        return attachment;
    }

    public Color getCurrentColor() {
        return EditorGlobals.editor.animateMode ? this.animateColor : this.setupColor;
    }

    public Color getCurrentDarkColor() {
        return EditorGlobals.editor.animateMode ? this.animatedDarkColor : this.setupDarkColor;
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String newName, boolean shouldSort) {
        this.name = newName;
    }

    @Override
    public Array getNameSiblings() {
        return this.skeleton.slots;
    }

    @Override
    public void delete() {
        this.skeleton.deleteSlot(this, true);
        for (AttachmentModel attachment : new Array<AttachmentModel>(this.skeleton.attachments)) {
            if (attachment.slot != this) continue;
            this.skeleton.deleteAttachment(attachment, true, true);
        }
    }

    @Override
    public Object duplicate(boolean duplicateKeys) {
        SlotModel copy = EditorGlobals.projectActions.duplicateSlot(this, this.bone, duplicateKeys, null);
        EditorGlobals.editor.invalidateActiveSkeleton();
        return copy;
    }

    public String toString() {
        return this.name;
    }

    public void changeBone(BoneModel bone) {
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            int count = this.skeleton.attachments.size;
            for (int j = 0; j < count; ++j) {
                AttachmentModel attachment = this.skeleton.attachments.get(j);
                if (attachment.slot != this || attachment.hasSkinPlaceholder()) continue;
                attachment.moveToBone(bone);
                attachment.rebindToBone(bone);
            }
            UnstableOrderedSet<TimelineGroupModel> changedGroups = new UnstableOrderedSet<>();
            for (AnimationModel animation : this.skeleton.animations) {
                TimelineGroupModel timelineGroupModel = animation.getBoneTimelineGroup(this.bone);
                if (timelineGroupModel == null) continue;
                for (int j = timelineGroupModel.timelines.size - 1; j >= 0; --j) {
                    TimelineModel timelineModel = timelineGroupModel.timelines.get(j);
                    if (timelineModel.slot != this && (timelineModel.pathConstraint == null || timelineModel.pathConstraint.targetSlot != this)) continue;
                    UndoManager.record(timelineGroupModel.timelines);
                    timelineGroupModel.timelines.removeValue(timelineModel, true);
                    TimelineModel newTimeline = animation.getOrCreateTimeline(bone, this, timelineModel.event, timelineModel.targetAttachment, timelineModel.ikConstraint, timelineModel.transformConstraint, timelineModel.pathConstraint, timelineModel.timelineClass);
                    TimelineGroupModel newGroup = newTimeline.timelineGroup;
                    UndoManager.record(newTimeline);
                    newTimeline.copyFrom(timelineModel, newGroup);
                    changedGroups.add(newGroup);
                }
                if (!timelineGroupModel.timelines.isEmpty()) continue;
                UndoManager.record(animation.timelineGroups);
                UndoManager.record(animation.summaryRebuildAction);
                animation.timelineGroups.removeValue(timelineGroupModel, true);
            }
            for (TimelineGroupModel changedGroup : changedGroups) {
                changedGroup.refreshTimeline();
            }
            if (changedGroups.notEmpty()) {
                ModelUiBridge.rebuildDopesheetRows();
            }
            UndoManager.record(this);
            this.bone = bone;
            for (int j = this.skeleton.pathConstraints.size - 1; j >= 0; --j) {
                PathConstraintModel pathConstraint = this.skeleton.pathConstraints.get(j);
                if (pathConstraint.hasValidTargets()) continue;
                this.skeleton.deletePathConstraint(pathConstraint);
                EditorGlobals.logWarning("Constraint deleted: " + EditorGlobals.describeConstraint(pathConstraint));
                ModelUiBridge.showStickyToast(EditorGlobals.localize("Constraints have been deleted."));
            }
            this.syncRuntimeSlot();
        }
    }

    @Override
    public Color getColor() {
        return this.getCurrentColor();
    }

    public void syncModelPass() {
        this.animateColor.set(this.setupColor);
        this.animatedDarkColor.set(this.setupDarkColor);
        this.animateAttachment = this.activeAttachment;
    }

    @Override
    public boolean isAnimated() {
        for (AnimationModel animation : this.skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                for (TimelineModel timelineModel : group.timelines) {
                    if (timelineModel.slot != this || timelineModel.timelineClass != TwoColorTimeline.class && timelineModel.timelineClass != AttachmentTimeline.class) continue;
                    return true;
                }
            }
        }
        int count = this.skeleton.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = this.skeleton.attachments.get(j);
            if (attachment.slot != this || !attachment.isKeyedInAnimations()) continue;
            return true;
        }
        return false;
    }

    public boolean hasRenderableAttachment() {
        int count = this.skeleton.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = this.skeleton.attachments.get(j);
            if (attachment.slot != this || !(attachment instanceof MeshAttachmentModel) && !(attachment instanceof RegionAttachmentModel) && !(attachment instanceof ClippingAttachmentModel)) continue;
            return true;
        }
        return false;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.skeleton;
    }
}

