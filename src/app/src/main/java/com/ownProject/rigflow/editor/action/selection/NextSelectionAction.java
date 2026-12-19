package com.ownProject.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.SelectionHistory;

public final class NextSelectionAction extends EditorAction {

    @Override
    public boolean execute() {
        SelectionHistory history = EditorGlobals.selectionHistory;
        if (!history.forwardHistory.isEmpty()) {
            Array<ItemTreeNode> selection = history.forwardHistory.pop();
            history.history.addLast(selection);
            history.restoreSelection(selection);
        }
        return true;
    }
}

