package com.ownProject.rigflow.editor.undo;

import com.ownProject.rigflow.test.Headless;
import com.ownProject.rigflow.test.Test;

import java.lang.reflect.Field;

import static com.ownProject.rigflow.test.Assert.*;

/** The recovered getStateHash() iterated the pending targets (model objects) as UndoRecords and threw ClassCastException. */
public class UndoManagerTest {
    private static UndoRecord pendingRecord() throws Exception {
        Headless.editor();
        Field f = UndoManager.class.getDeclaredField("undoRecord");
        f.setAccessible(true);
        return (UndoRecord)f.get(null);
    }

    @Test
    public void stateHashAcceptsModelTargets() throws Exception {
        UndoRecord record = pendingRecord();
        int before = record.targets.size;
        Object target = new Object();
        record.targets.add(target);
        record.targets.add("a recorded model");
        try {
            long hash1 = UndoManager.getStateHash();
            long hash2 = UndoManager.getStateHash();
            assertEquals("hash is stable", hash1, hash2);
            record.targets.removeValue(target, true);
            assertTrue("hash changes with the targets", UndoManager.getStateHash() != hash1);
        } finally {
            record.targets.truncate(before);
        }
    }
}
