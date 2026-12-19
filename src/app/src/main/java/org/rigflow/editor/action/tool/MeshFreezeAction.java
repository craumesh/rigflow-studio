package org.rigflow.editor.action.tool;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.properties.attachment.MeshAttachmentPropertyPanel;
import org.rigflow.editor.tree.TreePanel;

public final class MeshFreezeAction extends EditorAction {

    public MeshFreezeAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Table propertyPanel = EditorGlobals.tree;
        propertyPanel = ((TreePanel)propertyPanel).treePropertyContainer;
        if (propertyPanel instanceof MeshAttachmentPropertyPanel) {
            ((MeshAttachmentPropertyPanel)propertyPanel).freezeButton.toggle();
            return true;
        }
        return false;
    }
}

