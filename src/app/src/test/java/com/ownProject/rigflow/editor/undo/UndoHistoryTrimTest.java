package com.ownProject.rigflow.editor.undo;

import com.ownProject.rigflow.test.Headless;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Regression tests for {@link UndoHistory#trim(int)} cleanIndex and isDirty tracking.
 */
public class UndoHistoryTrimTest {
    private static void pushUndoRecords(UndoHistory history, int count) {
        Headless.editor();
        for (int i = 0; i < count; i++) {
            history.undoStack.add(new UndoRecord());
        }
    }

    @Test
    public void trimPreservesReachableCleanIndexAfterPartialEviction() {
        UndoHistory history = new UndoHistory();
        pushUndoRecords(history, 4);
        history.cleanIndex = 2;
        history.isDirty = false;

        history.trim(2);

        assertEquals("remaining stack size", 2, history.undoStack.size);
        assertEquals("cleanIndex shifted by evicted count", 0, history.cleanIndex);
        assertFalse("history remains cleanable when clean point survives", history.isDirty);

        // Even when clean point sits right at index 0 and record 0 is trimmed,
        // the saved state is still reachable by undoing all remaining records (index -1).
        UndoHistory boundary = new UndoHistory();
        pushUndoRecords(boundary, 3);
        boundary.cleanIndex = 0;
        boundary.isDirty = false;

        boundary.trim(2);

        assertEquals("boundary remaining stack size", 2, boundary.undoStack.size);
        assertEquals("cleanIndex shifts to -1 before remaining edits", -1, boundary.cleanIndex);
        assertFalse("boundary clean point still reachable at empty stack", boundary.isDirty);
    }

    @Test
    public void trimMarksDirtyWhenCleanPointIsEvicted() {
        UndoHistory fromEmpty = new UndoHistory();
        fromEmpty.cleanIndex = -1;
        fromEmpty.isDirty = false;
        pushUndoRecords(fromEmpty, 3);

        fromEmpty.trim(2);

        assertEquals("trimmed stack size", 2, fromEmpty.undoStack.size);
        assertEquals("evicted cleanIndex clamped to -1", -1, fromEmpty.cleanIndex);
        assertTrue("evicting transition from initial empty state marks dirty", fromEmpty.isDirty);

        UndoHistory pastSaved = new UndoHistory();
        pushUndoRecords(pastSaved, 4);
        pastSaved.cleanIndex = 0;
        pastSaved.isDirty = false;

        pastSaved.trim(2);

        assertEquals("pastSaved stack size", 2, pastSaved.undoStack.size);
        assertEquals("pastSaved cleanIndex clamped to -1", -1, pastSaved.cleanIndex);
        assertTrue("evicting record after saved state marks dirty", pastSaved.isDirty);
    }

    @Test
    public void trimZeroPreservesDirtyFlagWhenDirtyAndStaysCleanWhenClean() {
        UndoHistory cleanHistory = new UndoHistory();
        pushUndoRecords(cleanHistory, 2);
        cleanHistory.cleanIndex = 1;
        cleanHistory.isDirty = false;

        cleanHistory.trim(0);

        assertEquals("clean history cleared", 0, cleanHistory.undoStack.size);
        assertEquals("clean history cleanIndex reset", -1, cleanHistory.cleanIndex);
        assertFalse("clean history remains clean on trim(0)", cleanHistory.isDirty);

        UndoHistory dirtyHistory = new UndoHistory();
        pushUndoRecords(dirtyHistory, 2);
        dirtyHistory.cleanIndex = -1;
        dirtyHistory.isDirty = false;

        dirtyHistory.trim(0);

        assertEquals("dirty history cleared", 0, dirtyHistory.undoStack.size);
        assertTrue("dirty history stays dirty after trim(0)", dirtyHistory.isDirty);
    }

    @Test
    public void trimZeroWithUnlimitedMarksDirtyIfCleanStateWasInRedoStack() {
        Headless.editor();
        UndoHistory redoClean = new UndoHistory();
        redoClean.isUnlimited = true;
        redoClean.redoStack.add(new UndoRecord());
        redoClean.cleanIndex = 0;
        redoClean.isDirty = false;

        redoClean.trim(0);

        assertEquals("redoStack cleared", 0, redoClean.redoStack.size);
        assertTrue("dropping redo clean target marks unlimited history dirty", redoClean.isDirty);

        UndoHistory alreadyClean = new UndoHistory();
        alreadyClean.isUnlimited = true;
        alreadyClean.redoStack.add(new UndoRecord());
        alreadyClean.cleanIndex = -1;
        alreadyClean.isDirty = false;

        alreadyClean.trim(0);

        assertEquals("alreadyClean redoStack cleared", 0, alreadyClean.redoStack.size);
        assertFalse("clean history with redoStack does not become dirty", alreadyClean.isDirty);
    }
}
