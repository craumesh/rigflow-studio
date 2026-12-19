package com.ownProject.rigflow.editor.action.tool;

import com.badlogic.gdx.Gdx;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.properties.attachment.RegionAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.properties.attachment.RegionPropertyPanel;

public final class MeshEditMeshAction extends EditorAction {

    public MeshEditMeshAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        TreePropertyContainer treePropertyContainer = EditorGlobals.tree.treePropertyContainer;
        if (treePropertyContainer instanceof RegionPropertyPanel) {
            ((RegionPropertyPanel)treePropertyContainer).meshCheckBox.setChecked(true);
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    execute();
                }
            });
            return true;
        }
        if (treePropertyContainer instanceof RegionAttachmentPropertyPanel) {
            ((RegionAttachmentPropertyPanel)treePropertyContainer).editMeshButton.toggle();
            return true;
        }
        return false;
    }
}

