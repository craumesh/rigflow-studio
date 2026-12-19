package com.ownProject.rigflow.editor.undo;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

final class UndoHistory {
    final Array<UndoRecord> undoStack = new Array<>(256);
    final Array<UndoRecord> redoStack = new Array<>();
    boolean isDirty;
    int cleanIndex;
    public boolean isUnlimited;

    public void clearRedo() {
        this.redoStack.clear();
        if (this.cleanIndex >= this.undoStack.size) {
            this.cleanIndex = -1;
        }
    }

    public void clear() {
        this.undoStack.clear();
        this.redoStack.clear();
        this.isDirty = false;
        this.cleanIndex = -1;
    }

    public void trim(int maxSize) {
        if (this.isUnlimited) {
            if (maxSize == 0) {
                this.redoStack.clear();
                if (this.cleanIndex >= this.undoStack.size) {
                    this.isDirty = true;
                }
            }
            return;
        }
        if (maxSize == 0) {
            boolean wasDirty = this.isDirty || this.cleanIndex != this.undoStack.size - 1;
            this.clear();
            if (wasDirty) {
                this.isDirty = true;
            }
        } else {
            int excess = this.undoStack.size - maxSize;
            if (excess > 0) {
                this.undoStack.removeRange(0, excess - 1);
                this.cleanIndex -= excess;
                if (this.cleanIndex < -1) {
                    this.cleanIndex = -1;
                    this.isDirty = true;
                }
            }
        }
    }

    public void undo() {
        this.undo(EditorGlobals.editor.projectIO, UndoRefreshListener.NOOP);
    }

    void undo(ProjectIO projectIO, UndoRefreshListener refreshListener) {
        if (this.undoStack.isEmpty()) {
            return;
        }
        UndoRecord undoRecord = this.undoStack.pop();
        this.redoStack.add(undoRecord);
        undoRecord.restore(projectIO);
        this.refreshAfterChange(undoRecord.targets, refreshListener);
    }

    void redo(ProjectIO projectIO, UndoRefreshListener refreshListener) {
        if (this.redoStack.isEmpty()) {
            return;
        }
        UndoRecord redoneRecord = this.redoStack.pop();
        this.undoStack.add(redoneRecord);
        redoneRecord.restore(projectIO);
        this.refreshAfterChange(redoneRecord.targets, refreshListener);
    }

    void refreshAfterChange(Array<Object> changedObjects, UndoRefreshListener refreshListener) {
        EditorGlobals.assertMainThread();
        UnstableOrderedSet<TimelineGroupModel> affectedGroups = new UnstableOrderedSet<>();
        for (Object changed : changedObjects) {
            Object changedItem = changed;
            if (changed instanceof Array && ((Array<?>)changed).notEmpty()) {
                changedItem = ((Array<?>)changed).first();
            }
            if (changedItem instanceof AnimationKey) {
                affectedGroups.add(((AnimationKey)changedItem).timelineGroupModel);
            } else if (changedItem instanceof TimelineModel) {
                affectedGroups.add(((TimelineModel)changedItem).timelineGroup);
            } else if (changedItem instanceof MeshAttachmentModel) {
                ((MeshAttachmentModel)changedItem).clearTriangleEdges();
            }
        }
        for (TimelineGroupModel timelineGroupModel : affectedGroups) {
            timelineGroupModel.refreshTimeline();
        }
        if (EditorGlobals.editor != null && EditorGlobals.editor.project != null) {
            int skeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int j = 0; j < skeletonCount; ++j) {
                SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
                if (!skeletonModel.visible) continue;
                skeletonModel.updateWorldTransform();
                AnimationModel selectedAnimation = skeletonModel.getSelectedAnimation(true);
                if (selectedAnimation == null) continue;
                selectedAnimation.rebuildAnimation();
            }
            EditorGlobals.editor.activeAnimationsDirty = true;
        }
        UndoRefreshListener listener = refreshListener != null ? refreshListener : UndoRefreshListener.NOOP;
        listener.onAfterUndoOrRedo(changedObjects);
    }
}
