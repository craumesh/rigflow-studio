package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.mesh.MeshEditMode;

public final class EditMeshGenerateAction extends EditorAction {

    public EditMeshGenerateAction(int contextFlags) {
        super(contextFlags);
    }

    @Override
    public boolean execute() {
        if (!(EditorGlobals.editor.selectionMgr instanceof MeshEditMode)) {
            return false;
        }
        MeshEditMode.meshEditDialog.meshEditToolbar.generateButton.toggle();
        return true;
    }
}

