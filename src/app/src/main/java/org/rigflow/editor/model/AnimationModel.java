package org.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.DeferredAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.project.io.LegacyFlipYTimeline;
import org.rigflow.editor.project.io.ProjectIO;
import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.animation.AttachmentTimeline;
import org.rigflow.editor.runtime.animation.DeformTimeline;
import org.rigflow.editor.runtime.animation.DrawOrderTimeline;
import org.rigflow.editor.runtime.animation.EventTimeline;
import org.rigflow.editor.runtime.animation.IkConstraintTimeline;
import org.rigflow.editor.runtime.animation.MixBlend;
import org.rigflow.editor.runtime.animation.MixDirection;
import org.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import org.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import org.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.editor.runtime.animation.ScaleTimeline;
import org.rigflow.editor.runtime.animation.ShearTimeline;
import org.rigflow.editor.runtime.animation.SkeletonEvent;
import org.rigflow.editor.runtime.animation.Timeline;
import org.rigflow.editor.runtime.animation.TrackEntry;
import org.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import org.rigflow.editor.runtime.animation.TranslateTimeline;
import org.rigflow.editor.runtime.animation.TwoColorTimeline;
import org.rigflow.editor.runtime.constraint.ConstraintSolver;
import org.rigflow.editor.ui.tooltip.TooltipProvider;
import org.rigflow.editor.undo.UndoManager;

public final class AnimationModel extends EditorModelBase implements DuplicatableModel, HierarchyModel, EditorNodeItem, PostLoadNormalizable, TooltipProvider {
    private static final Array<SkeletonEvent> appliedEvents = new Array<>();
    private static final Array<Timeline> previousTimelines = new Array<>();
    @ModelField(id=1001, group="identity")
    public SkeletonModel skeleton;
    @ModelField(id=1002, group="identity")
    public String name;
    @ModelField(id=4001, group="collection")
    public Array<TimelineGroupModel> timelineGroups = new Array<>();
    @ModelField(id=1003, group="identity")
    public boolean selected;
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public TimelineGroupModel legacyTimelineGroup;
    @ModelField(id=1004, group="identity")
    public boolean exportEnabled = true;
    @ModelField(id=1005, group="identity")
    public boolean loopEnabled = true;
    @ModelField(id=1006, group="identity")
    public TreeFolderModel folder;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public boolean legacyFlag;
    @ModelField(id=9003, group="legacy")
    @Deprecated
    public int legacyId;
    public TimelineGroupModel summaryGroup;
    public final EditorAnimation animation = new EditorAnimation(this);
    public final DeferredAction summaryRebuildAction = createSummaryRebuildAction(this);

    private static DeferredAction createSummaryRebuildAction(AnimationModel model) {
        try {
            Class<?> cls = Class.forName("org.rigflow.editor.action.edit.AnimationSummaryRebuildAction");
            return (DeferredAction) cls.getDeclaredConstructor(AnimationModel.class, boolean.class).newInstance(model, true);
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            return null; // the runtime SDK has no editor actions
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public AnimationModel() {
        this.summaryGroup = new TimelineGroupModel();
        this.summaryGroup.animation = this;
        this.summaryGroup.expanded = false;
    }

    public AnimationModel(AnimationModel source, SkeletonModel skeletonModel) {
        this.summaryGroup = new TimelineGroupModel();
        this.summaryGroup.animation = this;
        this.summaryGroup.expanded = false;
        this.skeleton = skeletonModel;
        this.name = source.name;
        this.selected = source.selected;
        this.exportEnabled = source.exportEnabled;
        for (TimelineGroupModel sourceGroup : source.timelineGroups) {
            this.timelineGroups.add(new TimelineGroupModel(sourceGroup, this));
        }
        skeletonModel.animationsRoot.addItemInFolderPath(source.folder.getPath(), this, false);
        this.validateLoaded();
    }

    @Override
    public void normalizeLoaded() {
        if (this.folder == null) {
            this.skeleton.animationsRoot.addItem(this, false);
        }
    }

    @Override
    public void validateLoaded() {
        if (this.name.indexOf('/') != -1) {
            String fullPath = this.folder.getPath() + this.name.replaceAll("^[/\\s]+|[/\\s]+$", "");
            String newName = EditorGlobals.getFileName(fullPath).trim();
            if (newName.isEmpty()) {
                newName = "renamed";
            }
            TreeFolderModel targetFolder = this.skeleton.skinsRoot.findFolderForPath(fullPath);
            if (targetFolder != null) {
                newName = EditorGlobals.uniqueName(newName, targetFolder.items, null);
            }
            this.name = newName;
            this.skeleton.animationsRoot.addItemInFolderPath(EditorGlobals.getParentPath(fullPath), this, false);
            ProjectIO.addWarning("Moved animation to folders (forward slash disallowed): " + EditorGlobals.describeAnimation(this));
        }
        boolean fixedPlaceholderKeys = false;
        rescanGroups:
        while (true) {
            int groupCount = this.timelineGroups.size;
            for (int groupIndex = 0; groupIndex < groupCount; ++groupIndex) {
                TimelineGroupModel timelineGroup = this.timelineGroups.get(groupIndex);
                BoneModel bone = timelineGroup.bone;
                if (timelineGroup.bone != null && !this.skeleton.bones.contains(timelineGroup.bone, true)) {
                    this.timelineGroups.removeIndex(groupIndex);
                    ProjectIO.removeWithWarning(timelineGroup, "Removed timelines (invalid bone): " + EditorGlobals.describeTimelineGroup(timelineGroup));
                    continue rescanGroups;
                }
                if (timelineGroup.timelines.isEmpty()) {
                    this.timelineGroups.removeIndex(groupIndex);
                    ProjectIO.removeWithWarning(timelineGroup, "Removed empty dopesheet group: " + EditorGlobals.describeTimelineGroup(timelineGroup));
                    continue rescanGroups;
                }
                int timelineCount = timelineGroup.timelines.size;
                for (int timelineIndex = 0; timelineIndex < timelineCount; ++timelineIndex) {
                    TimelineModel timelineModel = timelineGroup.timelines.get(timelineIndex);
                    VertexAttachmentModel attachment = timelineModel.targetAttachment;
                    if (timelineModel.keys.isEmpty()) {
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        ProjectIO.removeWithWarning(timelineModel, "Removed empty dopesheet timeline: " + EditorGlobals.describeTimeline(timelineModel));
                        continue rescanGroups;
                    }
                    if (timelineModel.timelineClass == PlaceholderTimeline.class || timelineModel.timelineClass == LegacyFlipYTimeline.class) {
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        if (timelineGroup.timelines.isEmpty()) {
                            this.timelineGroups.removeIndex(groupIndex);
                            ProjectIO.removePendingIndexUpdate(timelineGroup);
                        }
                        ProjectIO.removeWithWarning(timelineModel, "Removed timeline (flip " + (timelineModel.timelineClass == PlaceholderTimeline.class ? "X" : "Y") + " no longer supported): " + EditorGlobals.describeTimeline(timelineModel));
                        continue rescanGroups;
                    }
                    if (attachment != null && !this.skeleton.attachments.contains(attachment, true)) {
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        if (timelineGroup.timelines.isEmpty()) {
                            this.timelineGroups.removeIndex(groupIndex);
                            ProjectIO.removePendingIndexUpdate(timelineGroup);
                        }
                        ProjectIO.removeWithWarning(timelineModel, "Removed deform timeline (attachment no longer exists): " + EditorGlobals.describeTimeline(timelineModel));
                        continue rescanGroups;
                    }
                    if (attachment != null && attachment.slot != timelineModel.slot) {
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        if (timelineGroup.timelines.isEmpty()) {
                            this.timelineGroups.removeIndex(groupIndex);
                            ProjectIO.removePendingIndexUpdate(timelineGroup);
                        }
                        TimelineModel movedTimeline = timelineModel.copyToSlot(attachment.slot, false, false);
                        if (movedTimeline == null) {
                            ProjectIO.removeWithWarning(timelineModel, "Removed deform timeline (wrong slot): " + EditorGlobals.describeTimeline(timelineModel));
                            continue rescanGroups;
                        }
                        ProjectIO.addWarning("Fixed deform timeline (wrong slot): " + EditorGlobals.describeTimeline(timelineModel));
                        movedTimeline.targetAttachment = attachment;
                        continue rescanGroups;
                    }
                    if (timelineModel.timelineClass == IkConstraintTimeline.class && timelineModel.ikConstraint == null) {
                        ProjectIO.removeWithWarning(timelineModel, "Removed invalid IK constraint timeline: " + EditorGlobals.describeTimeline(timelineModel));
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        if (!timelineGroup.timelines.isEmpty()) continue rescanGroups;
                        this.timelineGroups.removeIndex(groupIndex);
                        ProjectIO.removePendingIndexUpdate(timelineGroup);
                        continue rescanGroups;
                    }
                    if (timelineModel.timelineClass == DrawOrderTimeline.class && bone != null) {
                        ProjectIO.removeWithWarning(timelineModel, "Removed draw order timeline that has a bone: " + EditorGlobals.describeTimeline(timelineModel));
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        if (!timelineGroup.timelines.isEmpty()) continue rescanGroups;
                        this.timelineGroups.removeIndex(groupIndex);
                        ProjectIO.removePendingIndexUpdate(timelineGroup);
                        continue rescanGroups;
                    }
                    if (timelineModel.slot != null && !this.skeleton.slots.contains(timelineModel.slot, true)) {
                        ProjectIO.removeWithWarning(timelineModel, "Removed timeline (invalid slot): " + EditorGlobals.describeTimeline(timelineModel));
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        if (!timelineGroup.timelines.isEmpty()) continue rescanGroups;
                        this.timelineGroups.removeIndex(groupIndex);
                        ProjectIO.removePendingIndexUpdate(timelineGroup);
                        continue rescanGroups;
                    }
                    if (timelineModel.pathConstraint != null && timelineModel.pathConstraint.targetSlot.bone != bone) {
                        timelineGroup.timelines.removeIndex(timelineIndex);
                        if (timelineGroup.timelines.isEmpty()) {
                            this.timelineGroups.removeIndex(groupIndex);
                            ProjectIO.removePendingIndexUpdate(timelineGroup);
                        }
                        TimelineModel targetTimeline = this.getOrCreateTimeline(timelineModel.pathConstraint.targetSlot.bone, null, null, null, null, null, timelineModel.pathConstraint, timelineModel.timelineClass);
                        if (targetTimeline.keys.notEmpty()) {
                            ProjectIO.removeWithWarning(timelineModel, "Removed timeline (target slot's bone has a duplicate timeline): " + EditorGlobals.describeTimeline(timelineModel));
                            continue rescanGroups;
                        }
                        ProjectIO.addWarning("Moved timeline to target slot's bone: " + EditorGlobals.describeTimeline(timelineModel));
                        targetTimeline.copyFrom(timelineModel, targetTimeline.timelineGroup);
                        continue rescanGroups;
                    }
                    int keyCount = timelineModel.keys.size;
                    for (int j = 0; j < keyCount; ++j) {
                        AnimationKey key = timelineModel.keys.get(j);
                        if (key.attachmentModel == null || !key.attachmentModel.hasSkinPlaceholder()) continue;
                        key.attachmentModel = key.attachmentModel.skinPlaceholder;
                        fixedPlaceholderKeys = true;
                    }
                }
            }
            break;
        }
        if (fixedPlaceholderKeys) {
            ProjectIO.addWarning("Fixed animation keys (referenced an attachment under a skin placeholder): " + EditorGlobals.describeAnimation(this));
        }
        int groupCount = this.timelineGroups.size;
        for (int groupIndex = 0; groupIndex < groupCount; ++groupIndex) {
            TimelineGroupModel timelineGroup = this.timelineGroups.get(groupIndex);
            if (timelineGroup.bone != null || this.summaryGroup == timelineGroup || timelineGroup.timelines.first().timelineClass != IkConstraintTimeline.class) continue;
            this.timelineGroups.removeIndex(groupIndex);
            int timelineCount = timelineGroup.timelines.size;
            for (int j = 0; j < timelineCount; ++j) {
                TimelineModel ikTimeline = timelineGroup.timelines.get(j);
                TimelineModel targetTimeline = this.getIkConstraintTimeline(ikTimeline.ikConstraint.targetBone, ikTimeline.ikConstraint);
                int ikKeyCount = ikTimeline.keys.size;
                for (int k = 0; k < ikKeyCount; ++k) {
                    AnimationKey animationKey = ikTimeline.keys.get(k);
                    animationKey.timelineGroupModel = targetTimeline.timelineGroup;
                    animationKey.timeline = targetTimeline;
                    targetTimeline.keys.add(animationKey);
                }
            }
        }
        this.summaryGroup.rebuildAllSummaryKeys();
        for (TimelineGroupModel group : this.timelineGroups) {
            group.rebuildSummaryKeys();
        }
    }

    public void rebuildAnimation() {
        previousTimelines.clear();
        Array<Timeline> array = this.animation.timelines;
        if (array == null) {
            array = new Array<>();
        } else {
            previousTimelines.addAll(array);
            array.clear();
        }
        float duration = 0.0f;
        for (TimelineGroupModel timelineGroup : this.timelineGroups) {
            duration = Math.max(duration, timelineGroup.buildTimelines(this.skeleton.project.fps, array));
        }
        this.animation.duration = duration;
        for (int j = this.timelineGroups.size - 1; j >= 0; --j) {
            if (!this.timelineGroups.get(j).timelines.isEmpty()) continue;
            this.timelineGroups.removeIndex(j);
        }
        Array<TrackEntry> tracks = this.skeleton.animationState.tracks;
        int trackCount = tracks.size;
        for (int j = 0; j < trackCount; ++j) {
            this.updateTrackEntryDuration(tracks.get(j));
        }
        previousTimelines.clear();
    }

    private void updateTrackEntryDuration(TrackEntry trackEntry) {
        if (trackEntry == null) {
            return;
        }
        this.updateTrackEntryDuration(trackEntry.mixingFrom);
        if (trackEntry.animation == this.animation) {
            if (!this.skeleton.animationState.animationsChanged) {
                if (!this.animation.timelines.equals(previousTimelines)) {
                    this.skeleton.animationState.updateTimelineModes();
                }
            }
            if (trackEntry.loop) {
                if (trackEntry.animationEnd > 0.0f) {
                    float wrappedTrackTime = trackEntry.trackTime % trackEntry.animationEnd;
                    trackEntry.trackTime = wrappedTrackTime;
                }
            }
            float duration = this.animation.duration;
            trackEntry.animationEnd = duration;
        }
    }

    public void setSelected(boolean isSelected) {
        if (isSelected) {
            int animationCount = this.skeleton.animations.size;
            for (int j = 0; j < animationCount; ++j) {
                AnimationModel other = this.skeleton.animations.get(j);
                if (other == this || !other.selected) continue;
                UndoManager.record(other);
                other.selected = false;
                other.invalidateAnimation();
            }
        }
        if (this.selected != isSelected) {
            UndoManager.record(this);
        }
        this.selected = isSelected;
        if (!isSelected) {
            this.invalidateAnimation();
        }
    }

    public void invalidateAnimation() {
        this.animation.timelines.clear();
        int groupCount = this.timelineGroups.size;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel timelineGroup = this.timelineGroups.get(j);
            int timelineCount = timelineGroup.timelines.size;
            for (int k = 0; k < timelineCount; ++k) {
                TimelineModel timelineModel = timelineGroup.timelines.get(k);
                timelineModel.clearRuntimeTimeline();
                if (timelineModel.timelineClass != DeformTimeline.class) continue;
                int keyCount = timelineModel.keys.size;
                for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                    timelineModel.keys.get(keyIndex).invalidateDeformCache();
                }
            }
        }
    }

    public TimelineGroupModel getEventTimelineGroup() {
        for (TimelineGroupModel timelineGroup : this.timelineGroups) {
            if (!timelineGroup.isTimelineType(EventTimeline.class)) continue;
            return timelineGroup;
        }
        return null;
    }

    public TimelineGroupModel getDrawOrderTimelineGroup() {
        for (TimelineGroupModel timelineGroup : this.timelineGroups) {
            if (!timelineGroup.isTimelineType(DrawOrderTimeline.class)) continue;
            return timelineGroup;
        }
        return null;
    }

    public TimelineModel getRotateTimeline(BoneModel bone) {
        return this.getOrCreateTimeline(bone, null, null, null, null, null, null, RotateTimeline.class);
    }

    public TimelineModel getTranslateTimeline(BoneModel bone) {
        return this.getOrCreateTimeline(bone, null, null, null, null, null, null, TranslateTimeline.class);
    }

    public TimelineModel getScaleTimeline(BoneModel bone) {
        return this.getOrCreateTimeline(bone, null, null, null, null, null, null, ScaleTimeline.class);
    }

    public TimelineModel getShearTimeline(BoneModel bone) {
        return this.getOrCreateTimeline(bone, null, null, null, null, null, null, ShearTimeline.class);
    }

    public TimelineModel getAttachmentTimeline(BoneModel bone, SlotModel slotModel) {
        return this.getOrCreateTimeline(bone, slotModel, null, null, null, null, null, AttachmentTimeline.class);
    }

    public TimelineModel getTwoColorTimeline(BoneModel bone, SlotModel slotModel) {
        return this.getOrCreateTimeline(bone, slotModel, null, null, null, null, null, TwoColorTimeline.class);
    }

    public TimelineModel getDrawOrderTimeline() {
        return this.getOrCreateTimeline(null, null, null, null, null, null, null, DrawOrderTimeline.class);
    }

    public TimelineModel getEventTimeline(EventModel event) {
        return this.getOrCreateTimeline(null, null, event, null, null, null, null, EventTimeline.class);
    }

    public TimelineModel getDeformTimeline(BoneModel bone, SlotModel slotModel, VertexAttachmentModel vertexAttachmentModel) {
        return this.getOrCreateTimeline(bone, slotModel, null, vertexAttachmentModel, null, null, null, DeformTimeline.class);
    }

    public TimelineModel getIkConstraintTimeline(BoneModel bone, IkConstraintModel ikConstraint) {
        return this.getOrCreateTimeline(bone, null, null, null, ikConstraint, null, null, IkConstraintTimeline.class);
    }

    public TimelineModel getTransformConstraintTimeline(BoneModel bone, TransformConstraintModel transformConstraint) {
        return this.getOrCreateTimeline(bone, null, null, null, null, transformConstraint, null, TransformConstraintTimeline.class);
    }

    public TimelineModel getPathPositionTimeline(BoneModel bone, PathConstraintModel pathConstraint) {
        return this.getOrCreateTimeline(bone, null, null, null, null, null, pathConstraint, PathConstraintPositionTimeline.class);
    }

    public TimelineModel getPathSpacingTimeline(BoneModel bone, PathConstraintModel pathConstraint) {
        return this.getOrCreateTimeline(bone, null, null, null, null, null, pathConstraint, PathConstraintSpacingTimeline.class);
    }

    public TimelineModel getPathMixTimeline(BoneModel bone, PathConstraintModel pathConstraint) {
        return this.getOrCreateTimeline(bone, null, null, null, null, null, pathConstraint, PathConstraintMixTimeline.class);
    }

    public TimelineModel getOrCreateTimeline(BoneModel bone, SlotModel slot, EventModel event, VertexAttachmentModel attachment, IkConstraintModel ikConstraint, TransformConstraintModel transformConstraint, PathConstraintModel pathConstraint, Class<?> timelineClass) {
        if (bone != null && bone.skeleton != this.skeleton) {
            throw new RuntimeException("Bone is in different skeleton than animation.");
        }
        if (slot != null && slot.skeleton != this.skeleton) {
            throw new RuntimeException("Slot is in different skeleton than animation.");
        }
        if (event != null && event.skeleton != this.skeleton) {
            throw new RuntimeException("EventData is in different skeleton than animation.");
        }
        if (attachment != null && attachment.getActiveSkeleton() != this.skeleton) {
            throw new RuntimeException("Polygon is in different skeleton than animation.");
        }
        if (ikConstraint != null && ikConstraint.skeleton != this.skeleton) {
            throw new RuntimeException("IK constraint is in different skeleton than animation.");
        }
        if (transformConstraint != null && transformConstraint.skeleton != this.skeleton) {
            throw new RuntimeException("Transform constraint is in different skeleton than animation.");
        }
        if (pathConstraint != null && pathConstraint.skeleton != this.skeleton) {
            throw new RuntimeException("Path constraint is in different skeleton than animation.");
        }
        TimelineGroupModel targetGroup = null;
        boolean isDrawOrder = timelineClass == DrawOrderTimeline.class;
        if (isDrawOrder) {
            if (bone != null || slot != null) {
                throw new RuntimeException("Cannot specify a bone or slot for: " + slot);
            }
            for (TimelineGroupModel timelineGroup : this.timelineGroups) {
                if (!timelineGroup.isTimelineType(timelineClass)) continue;
                return timelineGroup.timelines.first();
            }
        } else if (event != null) {
            if (bone != null || slot != null) {
                throw new RuntimeException("Cannot specify a bone or slot for an event item.");
            }
            Array.ArrayIterator groupIterator = this.timelineGroups.iterator();
            while (groupIterator.hasNext()) {
                TimelineGroupModel eventGroup = (TimelineGroupModel)groupIterator.next();
                if (eventGroup.isTimelineType(EventTimeline.class)) {
                    for (TimelineModel eventTimeline : eventGroup.timelines) {
                        if (eventTimeline.event != event) continue;
                        return eventTimeline;
                    }
                    targetGroup = eventGroup;
                    break;
                }
            }
        } else {
            Array.ArrayIterator groupIterator = this.timelineGroups.iterator();
            while (groupIterator.hasNext()) {
                TimelineGroupModel boneGroup = (TimelineGroupModel)groupIterator.next();
                if (boneGroup.bone == bone) {
                    for (TimelineModel existingTimeline : boneGroup.timelines) {
                        if (existingTimeline.timelineClass != timelineClass || existingTimeline.slot != slot || existingTimeline.targetAttachment != attachment || existingTimeline.ikConstraint != ikConstraint || existingTimeline.transformConstraint != transformConstraint || existingTimeline.pathConstraint != pathConstraint) continue;
                        return existingTimeline;
                    }
                    targetGroup = boneGroup;
                    break;
                }
            }
        }
        TimelineModel timeline = new TimelineModel();
        timeline.timelineClass = timelineClass;
        timeline.slot = slot;
        timeline.event = event;
        timeline.targetAttachment = attachment;
        timeline.ikConstraint = ikConstraint;
        timeline.transformConstraint = transformConstraint;
        timeline.pathConstraint = pathConstraint;
        if (targetGroup == null) {
            targetGroup = new TimelineGroupModel();
            targetGroup.animation = this;
            targetGroup.bone = bone;
            if (isDrawOrder) {
                targetGroup.expanded = false;
            }
            UndoManager.record(this.timelineGroups);
            UndoManager.record(this.summaryRebuildAction);
            this.timelineGroups.add(targetGroup);
        } else {
            UndoManager.record(targetGroup.timelines);
        }
        targetGroup.timelines.add(timeline);
        timeline.timelineGroup = targetGroup;
        EditorGlobals.sort.sort(targetGroup.timelines, ModelComparator.timelineComparator);
        return timeline;
    }

    public Array<SkeletonEvent> applyFrameRange(float lastFrame, float frame, boolean loop, boolean forceRebuild) {
        this.skeleton.setToSetupPose();
        this.skeleton.updateRuntimeSkeleton(forceRebuild, false);
        this.rebuildAnimation();
        this.skeleton.runtimeSkeleton.setBonesToSetupPose();
        Array<ConstraintSolver> ikConstraints = this.skeleton.runtimeSkeleton.ikConstraints;
        int ikCount = ikConstraints.size;
        for (int ikIndex = 0; ikIndex < ikCount; ++ikIndex) {
            EditorIkConstraintAdapter ikConstraint = (EditorIkConstraintAdapter)ikConstraints.get(ikIndex);
            IkConstraintModel ikModel = ikConstraint.ikConstraintModel;
            ikConstraint.mix = ikModel.animateMix;
            ikConstraint.softness = ikModel.animateSoftness;
        }
        Array<ConstraintSolver> transformConstraints = this.skeleton.runtimeSkeleton.transformConstraints;
        int transformCount = transformConstraints.size;
        for (int transformIndex = 0; transformIndex < transformCount; ++transformIndex) {
            EditorTransformConstraintAdapter transformConstraint = (EditorTransformConstraintAdapter)transformConstraints.get(transformIndex);
            TransformConstraintModel transformModel = transformConstraint.transformConstraintModel;
            transformConstraint.rotateMix = transformModel.animateRotateMix;
            transformConstraint.translateMix = transformModel.animateTranslateMix;
            transformConstraint.scaleMix = transformModel.animateScaleMix;
            transformConstraint.shearMix = transformModel.animateShearMix;
        }
        Array<ConstraintSolver> pathConstraints = this.skeleton.runtimeSkeleton.pathConstraints;
        int pathCount = pathConstraints.size;
        for (int pathIndex = 0; pathIndex < pathCount; ++pathIndex) {
            EditorPathConstraintAdapter pathConstraint = (EditorPathConstraintAdapter)pathConstraints.get(pathIndex);
            PathConstraintModel pathModel = pathConstraint.pathConstraintModel;
            pathConstraint.position = pathModel.animatePosition;
            pathConstraint.spacing = pathModel.animateSpacing;
            pathConstraint.rotateMix = pathModel.animateRotateMix;
            pathConstraint.translateMix = pathModel.animateTranslateMix;
        }
        float fps = this.skeleton.project.fps;
        float savedDuration = this.animation.duration;
        float loopEndFrame = ModelUiBridge.getDopesheetLoopEndFrame();
        this.animation.duration = loopEndFrame != -1.0f ? loopEndFrame / fps : savedDuration;
        float time = frame / fps;
        float lastTime = lastFrame / fps;
        loop = loop && time < this.animation.duration;
        AnimationModel.appliedEvents.clear();
        this.animation.apply(this.skeleton.runtimeSkeleton, lastTime, time, loop, AnimationModel.appliedEvents, 1.0f, MixBlend.first, MixDirection.in);
        this.animation.duration = savedDuration;
        this.skeleton.syncFromRuntime();
        return AnimationModel.appliedEvents;
    }

    public void applyAtFrame(float frame, boolean loop, Skeleton skeleton) {
        appliedEvents.clear();
        float time = frame / this.skeleton.project.fps;
        this.animation.apply(skeleton, time, time, loop, appliedEvents, 1.0f, MixBlend.first, MixDirection.in);
        skeleton.updateWorldTransform();
    }

    public boolean hasKeyAt(float frame, Class<?> timelineClass, BoneModel bone, VertexAttachmentModel vertexAttachmentModel) {
        Object[] groups = this.timelineGroups.items;
        int groupCount = this.timelineGroups.size;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel timelineGroup = (TimelineGroupModel)groups[j];
            if (timelineGroup.bone != bone) continue;
            Object[] timelines = timelineGroup.timelines.items;
            int timelineCount = timelineGroup.timelines.size;
            for (int k = 0; k < timelineCount; ++k) {
                TimelineModel timelineModel = (TimelineModel)timelines[k];
                if (timelineModel.timelineClass != timelineClass || timelineModel.targetAttachment != vertexAttachmentModel || timelineModel.findKeyAtTime(frame) == null) continue;
                return true;
            }
        }
        return false;
    }

    public TimelineGroupModel getBoneTimelineGroup(BoneModel bone) {
        for (TimelineGroupModel timelineGroup : this.timelineGroups) {
            if (timelineGroup.bone != bone) continue;
            return timelineGroup;
        }
        return null;
    }

    public Array<AnimationKey> collectDeformKeys(VertexAttachmentModel vertexAttachmentModel) {
        Array<AnimationKey> keys = new Array<>();
        BoneModel bone = vertexAttachmentModel.slot.bone;
        for (TimelineGroupModel group : this.timelineGroups) {
            if (group.bone != bone) continue;
            for (TimelineModel timelineModel : group.timelines) {
                if (timelineModel.targetAttachment != vertexAttachmentModel) continue;
                keys.addAll(timelineModel.keys);
            }
        }
        return keys;
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String newName, boolean resort) {
        this.name = newName;
        if (resort) {
            EditorGlobals.recordAndSort(this.skeleton.animations);
            EditorGlobals.recordAndSort(this.folder.items);
            ModelUiBridge.markAnimationTreesDirty(this.skeleton);
        }
    }

    @Override
    public Array getNameSiblings() {
        return this.folder.items;
    }

    @Override
    public void delete() {
        UndoManager.record(this.skeleton.animations);
        this.skeleton.animations.removeValue(this, true);
        ModelUiBridge.markAnimationTreesDirty(this.skeleton);
        EditorGlobals.editor.invalidateActiveSkeleton();
        this.folder.removeItem(this);
    }

    @Override
    public Object duplicate(boolean includeChildren) {
        UndoManager.record(this.skeleton.animations);
        AnimationModel copy = new AnimationModel(this, this.skeleton);
        copy.name = EditorGlobals.uniqueName(this.name, this.skeleton.animations, null);
        this.skeleton.animations.add(copy);
        EditorGlobals.refreshItemName(copy);
        copy.setSelected(true);
        EditorGlobals.editor.invalidateActiveSkeleton();
        return copy;
    }

    public float getLastKeyTime() {
        float lastKeyTime = 0.0f;
        Object[] groups = this.timelineGroups.items;
        int groupCount = this.timelineGroups.size;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel timelineGroup = (TimelineGroupModel)groups[j];
            Object[] timelines = timelineGroup.timelines.items;
            int timelineCount = timelineGroup.timelines.size;
            for (int k = 0; k < timelineCount; ++k) {
                lastKeyTime = Math.max(lastKeyTime, ((TimelineModel)timelines[k]).keys.peek().time);
            }
        }
        return lastKeyTime;
    }

    @Override
    public TreeFolderModel getFolder() {
        return this.folder;
    }

    @Override
    public void setFolder(TreeFolderModel treeFolderModel) {
        if (treeFolderModel == null) {
            throw new IllegalArgumentException("folder cannot be null.");
        }
        this.folder = treeFolderModel;
    }

    @Override
    public String getFullPath() {
        return this.folder.getPath() + this.name;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.skeleton;
    }

    public String toString() {
        return this.name;
    }
}

