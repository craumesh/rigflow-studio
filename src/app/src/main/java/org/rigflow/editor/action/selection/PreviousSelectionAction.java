package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.tree.SelectionHistory;

public final class PreviousSelectionAction extends EditorAction {

    @Override
    public boolean execute() {
        SelectionHistory history = EditorGlobals.selectionHistory;
        if (history.treeSelection.isEmpty() && history.history.notEmpty()) {
            history.restoreSelection(history.history.last());
        } else if (history.history.size >= 2) {
            history.forwardHistory.add(history.history.removeLast());
            history.restoreSelection(history.history.last());
        }
        return true;
    }
}

