package com.ownProject.rigflow.editor.undo;

import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.lib.kryo.CachedField;
import com.ownProject.rigflow.editor.lib.kryo.KryoSerializer;
import com.ownProject.rigflow.editor.lib.kryo.TaggedFieldSerializer;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.utils.ObjectIdentityMap;
import java.util.function.Supplier;

/**
 * Instance-capable undo/redo engine backing {@link UndoManager} without direct dependencies on UI widgets or panels.
 */
public final class UndoEngine {
    final UndoHistory history = new UndoHistory();
    boolean batching;
    boolean disabled;
    int pauseDepth;
    UndoRecord pendingRecord = new UndoRecord();
    private final Supplier<ProjectIO> projectIOSupplier;
    private UndoRefreshListener refreshListener;

    public UndoEngine() {
        this(() -> EditorGlobals.editor.projectIO, UndoRefreshListener.NOOP);
    }

    public UndoEngine(Supplier<ProjectIO> projectIOSupplier, UndoRefreshListener refreshListener) {
        this.projectIOSupplier = projectIOSupplier != null ? projectIOSupplier : () -> EditorGlobals.editor.projectIO;
        this.refreshListener = refreshListener != null ? refreshListener : UndoRefreshListener.NOOP;
    }

    public synchronized UndoRefreshListener setRefreshListener(UndoRefreshListener listener) {
        UndoRefreshListener previous = this.refreshListener;
        this.refreshListener = listener != null ? listener : UndoRefreshListener.NOOP;
        return previous;
    }

    public synchronized UndoRefreshListener getRefreshListener() {
        return this.refreshListener;
    }

    public synchronized void setDisabled(boolean disabled) {
        this.commitPending("disabled|" + disabled);
        this.disabled = disabled;
    }

    public synchronized boolean isDisabled() {
        return this.disabled;
    }

    /** Temporarily suppresses record/unrecord without committing pending edits (reentrant; pair with resumeRecording in finally). */
    public synchronized void pauseRecording() {
        ++this.pauseDepth;
    }

    public synchronized void resumeRecording() {
        if (this.pauseDepth > 0) {
            --this.pauseDepth;
        }
    }

    public synchronized void setBatching(boolean batching) {
        if (batching) {
            this.commitPending("batch|true");
        }
        this.batching = batching;
        if (!batching) {
            this.commitPending("batch|false");
        }
    }

    public synchronized boolean isBatching() {
        return this.batching;
    }

    public synchronized long getStateHash() {
        long hash = 0L;
        for (UndoRecord historyRecord : this.history.undoStack) {
            hash = hash * 31L + historyRecord.hashCode();
        }
        for (Object pendingTarget : this.pendingRecord.targets) {
            hash = hash * 31L + pendingTarget.hashCode();
        }
        return hash * 31L + (this.history.undoStack.size * 37) + this.pendingRecord.targets.size;
    }

    public synchronized int getLatestRecordId() {
        if (this.history.undoStack.isEmpty()) {
            return 0;
        }
        return this.history.undoStack.peek().id;
    }

    public synchronized void beginGroup() {
        this.commitPending("next");
    }

    private ProjectIO requireProjectIO() {
        ProjectIO projectIO = this.projectIOSupplier.get();
        if (projectIO == null) {
            throw new IllegalStateException("ProjectIO is not available for undo serialization.");
        }
        return projectIO;
    }

    private synchronized void commitPending(String breadcrumbLabel) {
        if (this.batching) {
            return;
        }
        UndoRecord record = this.pendingRecord;
        EditorGlobals.assertMainThread();
        if (record.targets.notEmpty()) {
            ProjectIO projectIO = this.requireProjectIO();
            targetLoop: for (int index = record.targets.size - 1; index >= 0; --index) {
                Object target = record.targets.get(index);
                Object snapshot = record.snapshots.get(index);
                KryoSerializer<?> serializer = projectIO.kryo.getSerializer(target.getClass());
                if (serializer instanceof TaggedFieldSerializer) {
                    TaggedFieldSerializer taggedFieldSerializer = (TaggedFieldSerializer)serializer;
                    try {
                        for (CachedField cachedField : taggedFieldSerializer.getFields()) {
                            Object currentFieldValue = cachedField.getField().get(target);
                            Object snapshotFieldValue = cachedField.getField().get(snapshot);
                            if (currentFieldValue != null ? !currentFieldValue.equals(snapshotFieldValue) : snapshotFieldValue != null) continue targetLoop;
                        }
                    }
                    catch (Throwable e) {
                        throw new RuntimeException(e);
                    }
                } else if (!target.equals(snapshot)) continue;
                record.targets.removeIndex(index);
                record.snapshots.removeIndex(index);
            }
        }
        if (record.targets.isEmpty()) {
            for (int index = record.actions.size - 1; index >= 0; --index) {
                if (!record.actions.get(index).requiresChanges) continue;
                record.actions.removeIndex(index);
            }
        }
        if (record.targets.notEmpty() || record.actions.notEmpty()) {
            this.history.clearRedo();
            record.targets.shrink();
            record.snapshots.shrink();
            record.actions.shrink();
            if (!this.history.isUnlimited) {
                int overflow = this.history.undoStack.size - 200;
                if (overflow > 0) {
                    this.history.cleanIndex -= overflow;
                    this.history.undoStack.removeRange(0, overflow - 1);
                }
            }
            this.history.undoStack.add(record);
            this.pendingRecord = new UndoRecord();
        }
        if (breadcrumbLabel != null && (this.disabled && breadcrumbLabel.equals("disabled|false") || !this.disabled && !breadcrumbLabel.equals("disabled|false"))) {
            String managerClassName = UndoManager.class.getName();
            String engineClassName = UndoEngine.class.getName();
            StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
            int frameCount = stackTrace.length;
            for (int j = 2; j < frameCount; ++j) {
                StackTraceElement stackTraceElement = stackTrace[j];
                String className = stackTraceElement.getClassName();
                if (!className.startsWith(managerClassName) && !className.startsWith(engineClassName)) {
                    if (!breadcrumbLabel.isEmpty()) {
                        breadcrumbLabel = "|" + breadcrumbLabel;
                    }
                    DiagnosticContext.addBreadcrumb("undo" + breadcrumbLabel + " (" + className + ":" + stackTraceElement.getLineNumber() + ")");
                    break;
                }
            }
        }
    }

    public synchronized void commitGroup() {
        this.commitPending(null);
    }

    public synchronized void beginAndRecord(Object target) {
        this.commitPending("next");
        this.record(target);
    }

    public synchronized void record(Object target) {
        if (!this.disabled && this.pauseDepth == 0) {
            UndoRecord current = this.pendingRecord;
            if (target == null) {
                throw new IllegalArgumentException("object cannot be null.");
            }
            EditorGlobals.assertMainThread();
            if (target instanceof DeferredAction) {
                DeferredAction deferredAction = (DeferredAction)target;
                if (!current.actions.contains(deferredAction, true)) {
                    current.actions.add(deferredAction);
                }
            } else if (!current.targets.contains(target, true)) {
                ProjectIO projectIO = this.requireProjectIO();
                current.targets.add(target);
                current.snapshots.add(projectIO.copyObject(target));
            }
        }
    }

    public synchronized void unrecord(Object target) {
        if (!this.disabled && this.pauseDepth == 0) {
            UndoRecord current = this.pendingRecord;
            if (target instanceof DeferredAction) {
                DeferredAction deferredAction = (DeferredAction)target;
                current.actions.removeValue(deferredAction, true);
            } else {
                int index = current.targets.indexOf(target, true);
                if (index != -1) {
                    current.targets.removeIndex(index);
                    current.snapshots.removeIndex(index);
                }
            }
        }
    }

    public synchronized void clearHistory() {
        this.history.clear();
        this.pendingRecord = new UndoRecord();
    }

    public synchronized void rollbackTo(int recordId) {
        this.commitPending("reset|" + recordId);
        if (recordId > this.getLatestRecordId()) {
            return;
        }
        if (this.history.undoStack.notEmpty() && this.history.undoStack.peek().id > recordId) {
            ProjectIO projectIO = this.requireProjectIO();
            while (this.history.undoStack.notEmpty() && this.history.undoStack.peek().id > recordId) {
                this.history.undo(projectIO, this.refreshListener);
            }
        }
        this.history.clearRedo();
    }

    public synchronized void clearRedo() {
        this.history.clearRedo();
    }

    public synchronized void markClean() {
        this.commitPending(null);
        this.history.isDirty = false;
        this.history.trim(100);
        this.history.cleanIndex = this.history.undoStack.size - 1;
    }

    public synchronized void markDirty() {
        this.history.isDirty = true;
    }

    public synchronized boolean isClean() {
        if (this.history.isDirty) return false;
        if (this.history.cleanIndex != this.history.undoStack.size - 1) return false;
        if (!this.pendingRecord.targets.isEmpty()) return false;
        return this.pendingRecord.actions.isEmpty();
    }

    public synchronized void undo() {
        EditorGlobals.assertMainThread();
        this.commitPending("");
        if (this.history.undoStack.notEmpty()) {
            this.history.undo(this.requireProjectIO(), this.refreshListener);
        }
    }

    public synchronized void redo() {
        EditorGlobals.assertMainThread();
        this.commitPending("");
        if (this.history.redoStack.notEmpty()) {
            this.history.redo(this.requireProjectIO(), this.refreshListener);
        }
    }

    public synchronized boolean canRedo() {
        return this.history.redoStack.notEmpty();
    }

    public synchronized void setUnlimitedHistory(boolean unlimited) {
        this.history.isUnlimited = unlimited;
    }

    public synchronized void trimHistory(int maxSize) {
        this.history.trim(maxSize);
    }

    public synchronized void combineSince(int recordId) {
        this.commitPending("combine|" + recordId);
        if (recordId > this.getLatestRecordId()) {
            return;
        }
        OrderedSet<DeferredAction> combinedActions = new OrderedSet<>();
        ObjectIdentityMap combinedSnapshots = new ObjectIdentityMap();
        while (this.history.undoStack.notEmpty() && this.history.undoStack.peek().id > recordId) {
            UndoRecord poppedRecord = this.history.undoStack.pop();
            combinedActions.addAll(poppedRecord.actions);
            int targetCount = poppedRecord.targets.size;
            for (int j = 0; j < targetCount; ++j) {
                Object target = poppedRecord.targets.get(j);
                combinedSnapshots.get(target, null);
                combinedSnapshots.put(target, poppedRecord.snapshots.get(j));
            }
        }
        this.history.clearRedo();
        UndoRecord combined = new UndoRecord();
        combined.targets.ensureCapacity(combinedSnapshots.size);
        combined.snapshots.ensureCapacity(combinedSnapshots.size);
        for (Entry<Object, Object> entry : combinedSnapshots.entries()) {
            combined.targets.add(entry.key);
            combined.snapshots.add(entry.value);
        }
        combined.actions.addAll(combinedActions.orderedItems());
        this.pendingRecord = combined;
    }
}
