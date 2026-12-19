package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.EventData;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class EventModel extends EditorModelBase implements DuplicatableModel, HierarchyModel, EditorNodeItem, AnimationKeyedItem, PostLoadNormalizable, TooltipProvider {
    @ModelField(id=1001, group="identity")
    public SkeletonModel skeleton;
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public boolean legacyVisible;
    @ModelField(id=1002, group="identity")
    public String name;
    @ModelField(id=1003, group="identity")
    public int intValue;
    @ModelField(id=1004, group="identity")
    public float floatValue;
    @ModelField(id=1005, group="identity")
    public String stringValue = "";
    @ModelField(id=1006, group="identity")
    public String audioPath = "";
    @ModelField(id=1007, group="identity")
    public boolean exportEnabled = true;
    @ModelField(id=1008, group="identity")
    public float volume = 1.0f;
    @ModelField(id=1009, group="identity")
    public float balance;
    @ModelField(id=1010, group="identity")
    public TreeFolderModel folder;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public boolean legacyFlag;
    @ModelField(id=9003, group="legacy")
    @Deprecated
    public int legacyId;
    public final MutableEventData eventData = new MutableEventData();
    public AudioFileItem audioFile;

    public EventModel() {
    }

    public EventModel(EventModel event, SkeletonModel skeletonModel) {
        this.copyFrom(event);
        this.skeleton = skeletonModel;
        skeletonModel.eventsRoot.addItemInFolderPath(event.folder.getPath(), this, false);
    }

    public void copyFrom(EventModel event) {
        this.skeleton = event.skeleton;
        this.name = event.name;
        this.intValue = event.intValue;
        this.floatValue = event.floatValue;
        this.stringValue = event.stringValue;
        this.audioPath = event.audioPath;
        this.exportEnabled = event.exportEnabled;
        this.volume = event.volume;
        this.balance = event.balance;
        this.folder = event.folder;
    }

    public void copyFromKey(EventKey eventKey) {
        this.skeleton = eventKey.eventModel.skeleton;
        this.name = eventKey.eventModel.name;
        this.intValue = eventKey.intValue;
        this.floatValue = eventKey.floatValue;
        this.stringValue = eventKey.stringValue;
        this.audioPath = eventKey.eventModel.audioPath;
        this.volume = eventKey.volume;
        this.balance = eventKey.balance;
        this.folder = eventKey.eventModel.folder;
    }

    @Override
    public void normalizeLoaded() {
        if (this.folder == null) {
            this.skeleton.eventsRoot.addItem(this, false);
        }
        if (this.stringValue == null) {
            this.stringValue = "";
        }
        if (this.audioPath == null) {
            this.audioPath = "";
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
            this.skeleton.eventsRoot.addItemInFolderPath(EditorGlobals.getParentPath(fullPath), this, false);
            ProjectIO.addWarning("Moved event to folders (forward slash disallowed): " + EditorGlobals.describeEvent(this));
        }
    }

    public void updateEventData() {
        MutableEventData target = this.eventData;
        target.name = this.name;
        target.intValue = this.intValue;
        target.floatValue = this.floatValue;
        EventData eventData = target;
        if (this.stringValue == null) {
            throw new IllegalArgumentException("stringValue cannot be null.");
        }
        eventData.stringValue = this.stringValue;
        if (this.audioPath == null) {
            throw new IllegalArgumentException("audioPath cannot be null.");
        }
        eventData.audioPath = this.audioPath;
        target.volume = this.volume;
        target.balance = this.balance;
        this.audioFile = null;
        if (this.hasAudioPath() && this.skeleton != null && this.skeleton.audioNode != null) {
            ItemTreeNode node = this.skeleton.audioNode.getNodeByPath(this.audioPath);
            if (node != null && node.getValue() instanceof AudioFileItem) {
                this.audioFile = (AudioFileItem)node.getValue();
                this.audioFile.isUsed = true;
            }
        }
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String newName, boolean shouldSort) {
        this.name = newName;
        if (shouldSort) {
            EditorGlobals.recordAndSort(this.skeleton.events);
            EditorGlobals.recordAndSort(this.folder.items);
            ModelUiBridge.invalidateAudioKeyList();
        }
    }

    @Override
    public Array getNameSiblings() {
        return this.folder.items;
    }

    @Override
    public void delete() {
        this.skeleton.removeTimelinesMatching(t -> t.event == this, false);
        UndoManager.record(this.skeleton.events);
        this.skeleton.events.removeValue(this, true);
        this.folder.removeItem(this);
    }

    @Override
    public Object duplicate(boolean duplicateKeys) {
        UndoManager.record(this.skeleton.events);
        EventModel duplicate = new EventModel(this, this.skeleton);
        String baseName = this.name;
        duplicate.name = EditorGlobals.uniqueName(baseName, this.skeleton.events, null);
        this.skeleton.events.add(duplicate);
        EditorGlobals.refreshItemName(duplicate);
        if (duplicateKeys) {
            for (AnimationModel animation : duplicate.skeleton.animations) {
                boolean hasCopiedTimeline = false;
                TimelineGroupModel timelineGroupModel = animation.getEventTimelineGroup();
                if (timelineGroupModel == null) continue;
                int timelineCount = timelineGroupModel.timelines.size;
                for (int j = 0; j < timelineCount; ++j) {
                    TimelineModel sourceTimeline = timelineGroupModel.timelines.get(j);
                    if (sourceTimeline.event == this) {
                        TimelineModel timelineModel = new TimelineModel(sourceTimeline, timelineGroupModel, true);
                        timelineModel.event = duplicate;
                        int keyCount = timelineModel.keys.size;
                        for (int k = 0; k < keyCount; ++k) {
                            AnimationKey key = timelineModel.keys.get(k);
                            key.eventKey.eventModel = duplicate;
                            key.eventKey.update();
                        }
                        UndoManager.record(timelineGroupModel.timelines);
                        timelineGroupModel.timelines.add(timelineModel);
                        EditorGlobals.sort.sort(timelineGroupModel.timelines, ModelComparator.timelineComparator);
                        timelineGroupModel.refreshTimeline();
                        hasCopiedTimeline = true;
                        break;
                    }
                }
                if (!hasCopiedTimeline) continue;
                animation.rebuildAnimation();
            }
        }
        return duplicate;
    }

    public void setExportEnabled(boolean enabled) {
        UndoManager.record(this);
        this.exportEnabled = enabled;
    }

    @Override
    public boolean isAnimated() {
        for (AnimationModel animation : this.skeleton.animations) {
            TimelineGroupModel eventGroup = animation.getEventTimelineGroup();
            if (eventGroup == null) continue;
            for (TimelineModel timelineModel : eventGroup.timelines) {
                if (timelineModel.event != this) continue;
                return true;
            }
        }
        return false;
    }

    public boolean hasAudioPath() {
        return this.audioPath.length() > 0;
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

    public boolean matchesEventModel(EventModel event) {
        if (this == event) {
            return true;
        }
        if (event == null) {
            return false;
        }
        if (this.getClass() != event.getClass()) {
            return false;
        }
        if (Float.floatToIntBits(this.floatValue) != Float.floatToIntBits(event.floatValue)) {
            return false;
        }
        if (this.intValue != event.intValue) {
            return false;
        }
        if (this.stringValue == null) {
            if (event.stringValue != null) {
                return false;
            }
        } else if (!this.stringValue.equals(event.stringValue)) {
            return false;
        }
        if (Float.floatToIntBits(this.volume) != Float.floatToIntBits(event.volume)) {
            return false;
        }
        return Float.floatToIntBits(this.balance) == Float.floatToIntBits(event.balance);
    }
}

