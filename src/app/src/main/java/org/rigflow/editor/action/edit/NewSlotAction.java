package org.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.properties.bone.BoneEditPanel;
import org.rigflow.editor.tree.TreePanel;

public final class NewSlotAction extends EditorAction {

    public NewSlotAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Table propertyPanel = EditorGlobals.tree;
        propertyPanel = ((TreePanel)propertyPanel).treePropertyContainer;
        if (propertyPanel instanceof BoneEditPanel) {
            ((BoneEditPanel)propertyPanel).iconSelectBox.setSelected(EditorGlobals.localize("Slot"));
            return true;
        }
        return false;
    }
}

