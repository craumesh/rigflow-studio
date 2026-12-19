package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;

public final class EditMeshResetAction extends EditorAction {

    public EditMeshResetAction(int contextFlags) {
        super(contextFlags);
    }

    @Override
    public boolean execute() {
        if (!(EditorGlobals.editor.selectionMgr instanceof MeshEditMode)) {
            return false;
        }
        MeshEditMode.meshEditDialog.meshEditToolbar.resetButton.toggle();
        return true;
    }
}

