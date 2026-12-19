package com.ownProject.rigflow.editor.undo;

import com.badlogic.gdx.utils.Array;

/**
 * Listener invoked after an undo or redo restores model snapshots and synchronizes model runtime state.
 */
@FunctionalInterface
public interface UndoRefreshListener {
    UndoRefreshListener NOOP = changedObjects -> {
    };

    void onAfterUndoOrRedo(Array<Object> changedObjects);
}
