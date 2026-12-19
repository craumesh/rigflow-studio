package org.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.properties.bone.BoneEditPanel;
import org.rigflow.editor.properties.slot.SlotEditPanel;
import org.rigflow.editor.tree.TreePanel;

public final class NewSkinPlaceholderAction extends EditorAction {

    public NewSkinPlaceholderAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        Table propertyPanel = EditorGlobals.tree;
        propertyPanel = ((TreePanel)propertyPanel).treePropertyContainer;
        if (propertyPanel instanceof BoneEditPanel) {
            ((BoneEditPanel)propertyPanel).iconSelectBox.setSelected(EditorGlobals.localize("Skin Placeholder"));
            return true;
        }
        if (propertyPanel instanceof SlotEditPanel) {
            ((SlotEditPanel)propertyPanel).boneSelectBox.setSelected(EditorGlobals.localize("Skin Placeholder"));
            return true;
        }
        return false;
    }
}

