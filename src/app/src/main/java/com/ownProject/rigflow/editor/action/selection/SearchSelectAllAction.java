package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class SearchSelectAllAction extends EditorAction {

    @Override
    public boolean execute() {
        if (EditorGlobals.tree.searchMatches.isEmpty()) {
            return false;
        }
        EditorGlobals.tree.saveAndSyncSelection();
        int matchCount = EditorGlobals.tree.searchMatches.size;
        for (int j = 0; j < matchCount; ++j) {
            ItemTreeNode itemTreeNode = EditorGlobals.tree.searchMatches.get(j);
            itemTreeNode.expandTo();
            EditorGlobals.tree.addSelectedNode(itemTreeNode);
        }
        EditorGlobals.tree.refreshTree();
        return true;
    }
}

