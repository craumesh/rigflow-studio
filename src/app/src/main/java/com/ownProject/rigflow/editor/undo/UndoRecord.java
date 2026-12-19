package com.ownProject.rigflow.editor.undo;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;

public final class UndoRecord {
    final Array<Object> targets = new Array<>(8);
    final Array<Object> snapshots = new Array<>(8);
    final Array<DeferredAction> actions = new Array<>(2);
    final int id;

    public UndoRecord() {
        EditorGlobals.assertMainThread();
        int recordId = ++UndoManager.nextRecordId;
        if (UndoManager.nextRecordId == 0) {
            ++UndoManager.nextRecordId;
        }
        this.id = recordId;
    }

    public void restore() {
        this.restore(EditorGlobals.editor.projectIO);
    }

    void restore(ProjectIO projectIO) {
        EditorGlobals.assertMainThread();
        int count = this.targets.size;
        for (int j = 0; j < count; ++j) {
            Object target = this.targets.get(j);
            Object currentCopy = projectIO.copyObject(target);
            Object savedCopy = this.snapshots.get(j);
            projectIO.copyInto(savedCopy, target);
            this.snapshots.set(j, currentCopy);
        }
        for (DeferredAction deferredAction : this.actions) {
            deferredAction.execute();
        }
    }
}

