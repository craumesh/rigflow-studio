package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.mesh.MeshEditMode;

public final class EditMeshDimAction extends EditorAction {

    public EditMeshDimAction(int contextFlags) {
        super(contextFlags);
    }

    @Override
    public boolean execute() {
        if (!(EditorGlobals.editor.selectionMgr instanceof MeshEditMode)) {
            return false;
        }
        MeshEditMode.meshEditDialog.meshEditToolbar.dimCheckBox.toggle();
        return true;
    }
}

