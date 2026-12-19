package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.mesh.MeshEditDialog;
import org.rigflow.editor.mesh.MeshEditMode;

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

