package org.rigflow.editor.action.edit;

import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.properties.PropertyPanelBase;
import org.rigflow.editor.properties.TreePropertyContainer;
import org.rigflow.editor.tree.TreePanel;

public final class RenameAction extends EditorAction {

    @Override
    public boolean execute() {
        Table widget = EditorGlobals.tree;
        TreePropertyContainer propertyContainer = ((TreePanel)widget).treePropertyContainer;
        if (propertyContainer instanceof PropertyPanelBase) {
            PropertyPanelBase propertyPanelBase = (PropertyPanelBase)propertyContainer;
            widget = propertyPanelBase.renameButton;
            if (!((Button)widget).isDisabled()) {
                propertyPanelBase.renameButton.toggle();
            }
            return true;
        }
        return false;
    }
}

