package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.Timeline;

public class TimelineGroupModel implements NamedItem {
    @ModelField(id=1001, group="identity")
    public AnimationModel animation;
    @ModelField(id=1002, group="identity")
    public BoneModel bone;
    @ModelField(id=4001, group="collection")
    public Array<TimelineModel> timelines = new Array<>();
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public Array<TimelineModel> legacyTimelines;
    @ModelField(id=1003, group="identity")
    public boolean expanded = true;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public boolean legacyActive;
    @ModelField(id=9003, group="legacy")
    @Deprecated
    public boolean legacyFlag;
    @ModelField(id=9004, group="legacy")
    @Deprecated
    public int legacyId;
    public final Array<AnimationKey> summaryKeys = new Array<>();
    public final Array<AnimationKey> visibleGroupKeys = new Array<>();
    public int visibleRowCount;

    public TimelineGroupModel() {
    }

    public TimelineGroupModel(TimelineGroupModel source, AnimationModel animation) {
        this.animation = animation;
        if (source.bone != null) {
            this.bone = animation.skeleton.findBone(source.bone.name);
            if (this.bone == null) {
                throw new RuntimeException("Bone not found: " + source.bone.name);
            }
        }
        for (TimelineModel timelineModel : source.timelines) {
            this.timelines.add(new TimelineModel(timelineModel, this, true));
        }
        this.expanded = source.expanded;
    }

    public float buildTimelines(float fps, Array<Timeline> outTimelines) {
        EditorGlobals.sort.sort(this.timelines, ModelComparator.timelineComparator);
        int boneIndex;
        for (boneIndex = this.timelines.size - 1; boneIndex >= 0; --boneIndex) {
            if (!this.timelines.get(boneIndex).keys.isEmpty()) continue;
            this.timelines.removeIndex(boneIndex);
        }
        boneIndex = this.bone == null ? -1 : this.bone.index;
        float maxTime = 0.0f;
        int timelineCount = this.timelines.size;
        for (int j = 0; j < timelineCount; ++j) {
            TimelineModel timelineModel = this.timelines.get(j);
            if (timelineModel.buildTimeline(fps, boneIndex)) {
                outTimelines.add(timelineModel.runtimeTimeline);
            }
            maxTime = Math.max(maxTime, timelineModel.keys.peek().time);
        }
        return maxTime / fps;
    }

    public void addSummaryKey(AnimationKey key) {
        boolean isAnimationSummary = this == this.animation.summaryGroup;
        float time = key.time;
        int insertIndex = -1;
        Object[] summaryKeys = this.summaryKeys.items;
        int keyCount = this.summaryKeys.size;
        for (int j = 0; j < keyCount; ++j) {
            AnimationKey existingKey = (AnimationKey)summaryKeys[j];
            float existingTime = existingKey.time;
            if (existingTime == time) {
                if (isAnimationSummary) {
                    key.animationSummaryKey = existingKey;
                } else {
                    key.animationKey = existingKey;
                }
                existingKey.childKeys.add(key);
                return;
            }
            if (existingTime > time) {
                insertIndex = j;
                break;
            }
        }
        AnimationKey summaryKey = new AnimationKey(this);
        summaryKey.childKeys.add(key);
        summaryKey.time = time;
        if (isAnimationSummary) {
            key.animationSummaryKey = summaryKey;
        } else {
            key.animationKey = summaryKey;
        }
        if (insertIndex != -1) {
            this.summaryKeys.insert(insertIndex, summaryKey);
        } else {
            this.summaryKeys.add(summaryKey);
        }
    }

    public void rebuildAllSummaryKeys() {
        this.summaryKeys.clear();
        int groupCount = this.animation.timelineGroups.size;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel group = this.animation.timelineGroups.get(j);
            int timelineCount = group.timelines.size;
            for (int k = 0; k < timelineCount; ++k) {
                TimelineModel timelineModel = group.timelines.get(k);
                if (!ModelUiBridge.isDopesheetTimelineShown(timelineModel.timelineClass)) continue;
                int keyCount = timelineModel.keys.size;
                for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                    AnimationKey key = timelineModel.keys.get(keyIndex);
                    this.addSummaryKey(key);
                }
            }
        }
    }

    public void rebuildSummaryKeys() {
        this.summaryKeys.clear();
        int timelineCount = this.timelines.size;
        for (int j = 0; j < timelineCount; ++j) {
            TimelineModel timelineModel = this.timelines.get(j);
            if (!ModelUiBridge.isDopesheetTimelineShown(timelineModel.timelineClass)) continue;
            int keyCount = timelineModel.keys.size;
            for (int k = 0; k < keyCount; ++k) {
                AnimationKey key = timelineModel.keys.get(k);
                this.addSummaryKey(key);
            }
        }
    }

    public void refreshTimeline() {
        this.rebuildSummaryKeys();
        this.animation.summaryGroup.removeSummaryKeysForGroup(this);
        this.animation.summaryGroup.addSummaryKeysForGroup(this);
    }

    private void removeSummaryKeysForGroup(TimelineGroupModel group) {
        for (int j = this.summaryKeys.size - 1; j >= 0; --j) {
            AnimationKey summaryKey = this.summaryKeys.get(j);
            for (int k = summaryKey.childKeys.size - 1; k >= 0; --k) {
                if (summaryKey.childKeys.get(k).timelineGroupModel != group) continue;
                summaryKey.childKeys.removeIndex(k);
            }
            if (!summaryKey.childKeys.isEmpty()) continue;
            this.summaryKeys.removeIndex(j);
        }
    }

    private void addSummaryKeysForGroup(TimelineGroupModel group) {
        int summaryCount = group.summaryKeys.size;
        for (int j = 0; j < summaryCount; ++j) {
            AnimationKey summaryKey = group.summaryKeys.get(j);
            int childKeyCount = summaryKey.childKeys.size;
            for (int k = 0; k < childKeyCount; ++k) {
                this.addSummaryKey(summaryKey.childKeys.get(k));
            }
        }
    }

    public boolean isTimelineType(Class<?> timelineClass) {
        return this.bone == null && this.animation.summaryGroup != this && this.timelines.notEmpty() && this.timelines.first().timelineClass == timelineClass;
    }

    public boolean isBoneGroup() {
        return this.bone != null;
    }

    public boolean isExpandable() {
        return this.bone != null || this.isTimelineType(EventTimeline.class);
    }

    public TimelineModel findTimeline(SlotModel slotModel, EventModel event, VertexAttachmentModel vertexAttachmentModel, IkConstraintModel ikConstraint, TransformConstraintModel transformConstraintModel, PathConstraintModel pathConstraint, Class<?> timelineClass) {
        if (timelineClass == DrawOrderTimeline.class) {
            if (this.isTimelineType(DrawOrderTimeline.class)) {
                return this.timelines.first();
            }
            return null;
        }
        if (event != null) {
            if (this.isTimelineType(EventTimeline.class)) {
                for (TimelineModel timelineModel : this.timelines) {
                    if (timelineModel.event != event) continue;
                    return timelineModel;
                }
            }
            return null;
        }
        for (TimelineModel timeline : this.timelines) {
            if (timeline.timelineClass != timelineClass || timeline.slot != slotModel || timeline.targetAttachment != vertexAttachmentModel || timeline.ikConstraint != ikConstraint || timeline.transformConstraint != transformConstraintModel || timeline.pathConstraint != pathConstraint) continue;
            return timeline;
        }
        return null;
    }

    public boolean hasVisibleTimeline() {
        Object[] timelineItems = this.timelines.items;
        int timelineCount = this.timelines.size;
        for (int j = 0; j < timelineCount; ++j) {
            if (!((TimelineModel)timelineItems[j]).isVisible()) continue;
            return true;
        }
        return false;
    }

    @Override
    public String getItemName() {
        return this.animation.name;
    }
}

