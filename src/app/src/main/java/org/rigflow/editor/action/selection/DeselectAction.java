package org.rigflow.editor.action.selection;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;

public final class DeselectAction extends EditorAction {

    @Override
    public boolean execute() {
        EditorGlobals.editor.selectionMgr.selectionBox.cursor = null;
        if (EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            EditorGlobals.editor.selectionMgr.clear();
            EditorGlobals.editor.selectionMgr.selectionBox.onSelectionCleared();
        } else {
            if (EditorGlobals.editor.cancelMode()) {
                return true;
            }
            EditorGlobals.tree.saveAndSyncSelection();
            EditorGlobals.editor.selectionMgr.clearSelection();
        }
        EditorGlobals.editor.selectionMgr.updateHover();
        return true;
    }
}

