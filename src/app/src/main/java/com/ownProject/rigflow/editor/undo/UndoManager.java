package com.ownProject.rigflow.editor.undo;

/**
 * Static facade over the default {@link UndoEngine}. Retains {@code undoHistory}, {@code isBatching}, and
 * {@code undoRecord} fields for existing test reflection contracts.
 */
public class UndoManager {
    private static final UndoEngine DEFAULT_ENGINE = new UndoEngine();
    private static final UndoHistory undoHistory = DEFAULT_ENGINE.history;
    private static boolean isBatching;
    private static UndoRecord undoRecord = DEFAULT_ENGINE.pendingRecord;
    static int nextRecordId;

    private static void syncLegacyFields() {
        isBatching = DEFAULT_ENGINE.batching;
        undoRecord = DEFAULT_ENGINE.pendingRecord;
    }

    public static UndoEngine getDefaultEngine() {
        return DEFAULT_ENGINE;
    }

    public static synchronized UndoRefreshListener setRefreshListener(UndoRefreshListener listener) {
        return DEFAULT_ENGINE.setRefreshListener(listener);
    }

    public static synchronized UndoRefreshListener getRefreshListener() {
        return DEFAULT_ENGINE.getRefreshListener();
    }

    public static synchronized void setDisabled(boolean disabled) {
        try {
            DEFAULT_ENGINE.setDisabled(disabled);
        } finally {
            syncLegacyFields();
        }
    }

    public static boolean isDisabled() {
        return DEFAULT_ENGINE.isDisabled();
    }

    /** Temporarily suppresses record/unrecord without committing pending edits (reentrant; pair with resumeRecording in finally). */
    public static synchronized void pauseRecording() {
        DEFAULT_ENGINE.pauseRecording();
    }

    public static synchronized void resumeRecording() {
        DEFAULT_ENGINE.resumeRecording();
    }

    public static synchronized void setBatching(boolean batching) {
        try {
            DEFAULT_ENGINE.setBatching(batching);
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized long getStateHash() {
        return DEFAULT_ENGINE.getStateHash();
    }

    public static synchronized int getLatestRecordId() {
        return DEFAULT_ENGINE.getLatestRecordId();
    }

    public static synchronized void beginGroup() {
        try {
            DEFAULT_ENGINE.beginGroup();
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void commitGroup() {
        try {
            DEFAULT_ENGINE.commitGroup();
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void beginAndRecord(Object target) {
        try {
            DEFAULT_ENGINE.beginAndRecord(target);
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void record(Object target) {
        try {
            DEFAULT_ENGINE.record(target);
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void unrecord(Object target) {
        try {
            DEFAULT_ENGINE.unrecord(target);
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void clearHistory() {
        try {
            DEFAULT_ENGINE.clearHistory();
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void rollbackTo(int recordId) {
        try {
            DEFAULT_ENGINE.rollbackTo(recordId);
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void clearRedo() {
        DEFAULT_ENGINE.clearRedo();
    }

    public static synchronized void markClean() {
        try {
            DEFAULT_ENGINE.markClean();
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void markDirty() {
        DEFAULT_ENGINE.markDirty();
    }

    public static synchronized boolean isClean() {
        return DEFAULT_ENGINE.isClean();
    }

    public static synchronized void undo() {
        try {
            DEFAULT_ENGINE.undo();
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized void redo() {
        try {
            DEFAULT_ENGINE.redo();
        } finally {
            syncLegacyFields();
        }
    }

    public static synchronized boolean canRedo() {
        return DEFAULT_ENGINE.canRedo();
    }

    public static synchronized void setUnlimitedHistory(boolean unlimited) {
        DEFAULT_ENGINE.setUnlimitedHistory(unlimited);
    }

    public static synchronized void trimHistory(int maxSize) {
        DEFAULT_ENGINE.trimHistory(maxSize);
    }

    public static synchronized void combineSince(int recordId) {
        try {
            DEFAULT_ENGINE.combineSince(recordId);
        } finally {
            syncLegacyFields();
        }
    }
}
