package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.MeshEditDialog;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;

public final class EditMeshDeformedAction extends EditorAction {

    public EditMeshDeformedAction(int contextFlags) {
        super(contextFlags);
    }

    @Override
    public boolean execute() {
        if (!(EditorGlobals.editor.selectionMgr instanceof MeshEditMode)) {
            return false;
        }
        MeshEditDialog dialog = MeshEditMode.meshEditDialog;
        if (dialog.currentPanel != dialog.meshEditToolbar) {
            return false;
        }
        MeshEditMode.meshEditDialog.meshEditToolbar.deformedCheckBox.toggle();
        return true;
    }
}

