package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class RedundantKeyCleaner {
    private final boolean recordUndo;
    private UnstableOrderedSet<TimelineGroupModel> modifiedGroups = new UnstableOrderedSet<>();
    public int removedCount = 0;
    private float lastKeyTime;
    private AnimationKey lastKey;
    private boolean recordedUndo;

    public RedundantKeyCleaner() {
        this(true);
    }

    public RedundantKeyCleaner(boolean recordUndo) {
        this.recordUndo = recordUndo;
    }

    public void cleanUp(AnimationModel animation) {
        this.lastKeyTime = animation.getLastKeyTime();
        this.lastKey = null;
        boolean recordedGroups = false;
        for (int j = animation.timelineGroups.size - 1; j >= 0; --j) {
            TimelineGroupModel timelineGroup = animation.timelineGroups.get(j);
            boolean recordedTimelines = false;
            for (int k = timelineGroup.timelines.size - 1; k >= 0; --k) {
                TimelineModel timelineModel = timelineGroup.timelines.get(k);
                Array<AnimationKey> keys = timelineModel.keys;
                this.recordedUndo = false;
                if (timelineModel.timelineClass == EventTimeline.class) continue;
                if (timelineModel.timelineClass == DrawOrderTimeline.class || timelineModel.timelineClass == AttachmentTimeline.class) {
                    this.removeRedundantDiscreteKeys(keys);
                } else {
                    this.removeRedundantKeys(keys);
                }
                if (!keys.isEmpty()) continue;
                if (!recordedTimelines) {
                    recordedTimelines = true;
                    if (this.recordUndo) {
                        UndoManager.record(timelineGroup.timelines);
                    }
                }
                timelineGroup.timelines.removeIndex(k);
            }
            if (!timelineGroup.timelines.isEmpty()) continue;
            if (!recordedGroups) {
                recordedGroups = true;
                if (this.recordUndo) {
                    UndoManager.record(animation.timelineGroups);
                }
            }
            animation.timelineGroups.removeIndex(j);
        }
        if (animation.getLastKeyTime() != this.lastKeyTime) {
            if (!animation.timelineGroups.contains(this.lastKey.timeline.timelineGroup, true)) {
                animation.timelineGroups.add(this.lastKey.timeline.timelineGroup);
            }
            if (!this.lastKey.timeline.timelineGroup.timelines.contains(this.lastKey.timeline, true)) {
                this.lastKey.timeline.timelineGroup.timelines.add(this.lastKey.timeline);
                EditorGlobals.sort.sort(this.lastKey.timeline.timelineGroup.timelines, ModelComparator.timelineComparator);
            }
            this.lastKey.timeline.keys.add(this.lastKey);
            --this.removedCount;
        }
    }

    public void refreshAndReport() {
        OrderedSetIterator<TimelineGroupModel> groupIterator = this.modifiedGroups.iterator();
        while (groupIterator.hasNext()) {
            TimelineGroupModel timelineGroup = groupIterator.next();
            timelineGroup.refreshTimeline();
        }
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
        if (this.removedCount == 1) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("1 key has been deleted."));
        } else {
            EditorGlobals.ui.showToast(EditorGlobals.localizeFormat("%1 keys have been deleted.", this.removedCount));
        }
    }

    private void removeRedundantKeys(Array<AnimationKey> keys) {
        AnimationKey key;
        AnimationKey otherKey;
        while (keys.size >= 2) {
            key = keys.first();
            otherKey = keys.get(1);
            if (!key.matchesSetupPose() || !key.hasSameValue(otherKey)) break;
            this.removeKey(keys, 0);
        }
        while (keys.size >= 2) {
            key = keys.peek();
            otherKey = keys.get(keys.size - 2);
            if (!key.hasSameValue(otherKey)) break;
            this.removeKey(keys, keys.size - 1);
        }
        for (int j = 1; j < keys.size - 1 && keys.size >= 3; ++j) {
            otherKey = keys.get(j);
            if (j > 0 && !otherKey.hasSameValue(keys.get(j - 1)) || j < keys.size - 1 && !otherKey.hasSameValue(keys.get(j + 1))) continue;
            this.removeKey(keys, j);
            --j;
        }
        if (keys.size == 1 && keys.first().matchesSetupPose()) {
            this.removeKey(keys, 0);
        }
    }

    private void removeRedundantDiscreteKeys(Array<AnimationKey> keys) {
        while (keys.notEmpty() && keys.first().matchesSetupPose()) {
            this.removeKey(keys, 0);
        }
        for (int j = 1; j < keys.size && keys.size >= 2; ++j) {
            AnimationKey key = keys.get(j);
            if (!key.hasSameValue(keys.get(j - 1))) continue;
            this.removeKey(keys, j);
            --j;
        }
        if (keys.size == 1 && keys.first().matchesSetupPose()) {
            this.removeKey(keys, 0);
        }
    }

    private void removeKey(Array<AnimationKey> keys, int index) {
        if (!this.recordedUndo) {
            this.recordedUndo = true;
            if (this.recordUndo) {
                UndoManager.record(keys);
            }
            this.modifiedGroups.add(keys.first().timeline.timelineGroup);
        }
        AnimationKey animationKey = keys.removeIndex(index);
        if (this.lastKey == null && MathUtils.isEqual(animationKey.time, this.lastKeyTime)) {
            this.lastKey = animationKey;
        }
        ++this.removedCount;
    }
}

